package com.tonbiattack.museautoapprove.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.SettingsRepository
import com.tonbiattack.museautoapprove.notify.OfficialNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 公式 Muse アプリ（com.facebook.aura）の画面を読み取り、承認待ちらしい表示を
 * 見つけたときだけ通知する。許可・拒否ボタンは押さない。
 *
 * 読み取り対象は accessibility-service の packageNames で公式アプリに限定している。
 * 画面の文言は判定にだけ使い、保存・送信しない。
 */
class MuseAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var notifier: OfficialNotifier
    private var settings = AppSettings()
    private var lastNotifiedAt = 0L
    private var cancelPending = false

    private val cancelNotification = Runnable {
        cancelPending = false
        notifier.cancel()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        settingsRepository = SettingsRepository(this)
        notifier = OfficialNotifier(this).also { it.ensureChannel() }
        scope.launch {
            settingsRepository.settings.collect { current ->
                settings = current
                if (!current.officialDetectionEnabled || current.emergencyStopped) {
                    handler.removeCallbacks(cancelNotification)
                    cancelPending = false
                    notifier.cancel()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!settings.officialDetectionEnabled || settings.emergencyStopped) return
        if (event.packageName?.toString() != OfficialApprovalDetector.OFFICIAL_PACKAGE) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            -> scan()
            else -> Unit
        }
    }

    private fun scan() {
        val root = rootInActiveWindow ?: run {
            scheduleCancel()
            return
        }
        // イベント元が公式アプリでも、前面のウィンドウが別アプリ（IME・確認ダイアログ等）
        // のことがある。読み取り対象をもう一度パッケージ名で確認する。
        if (root.packageName?.toString() != OfficialApprovalDetector.OFFICIAL_PACKAGE) {
            @Suppress("DEPRECATION")
            root.recycle()
            scheduleCancel()
            return
        }
        val detection = try {
            OfficialApprovalDetector.detect(
                OfficialApprovalDetector.OFFICIAL_PACKAGE,
                collectNodes(root),
            )
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }

        if (detection.detected) {
            handler.removeCallbacks(cancelNotification)
            cancelPending = false
            val now = SystemClock.elapsedRealtime()
            if (now - lastNotifiedAt >= NOTIFY_INTERVAL_MS) {
                lastNotifiedAt = now
                notifier.notifyPending()
            }
        } else {
            scheduleCancel()
        }
    }

    private fun scheduleCancel() {
        if (cancelPending) return
        cancelPending = true
        handler.postDelayed(cancelNotification, CANCEL_DELAY_MS)
    }

    private fun collectNodes(root: AccessibilityNodeInfo): List<OfficialNode> {
        val nodes = ArrayList<OfficialNode>(64)
        visit(root, 0, ancestorClickable = false, out = nodes)
        return nodes
    }

    private fun visit(
        node: AccessibilityNodeInfo,
        depth: Int,
        ancestorClickable: Boolean,
        out: MutableList<OfficialNode>,
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_NODES) return

        val password = node.isPassword
        val text = if (password) {
            ""
        } else {
            buildString {
                node.text?.toString()?.take(MAX_TEXT_LENGTH)?.let(::append)
                if (isEmpty()) {
                    node.contentDescription?.toString()?.take(MAX_TEXT_LENGTH)?.let(::append)
                }
            }
        }
        val clickable = ancestorClickable || node.isClickable
        out += OfficialNode(
            text = text,
            clickable = clickable,
            editable = node.isEditable,
            password = password,
        )

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            try {
                visit(child, depth + 1, clickable, out)
            } finally {
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(cancelNotification)
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val NOTIFY_INTERVAL_MS = 20_000L
        const val CANCEL_DELAY_MS = 4_000L
        const val MAX_DEPTH = 40
        const val MAX_NODES = 300
        const val MAX_TEXT_LENGTH = 500
    }
}
