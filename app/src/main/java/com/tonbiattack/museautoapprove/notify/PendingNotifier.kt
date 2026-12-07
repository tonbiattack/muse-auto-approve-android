package com.tonbiattack.museautoapprove.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tonbiattack.museautoapprove.MainActivity
import com.tonbiattack.museautoapprove.R

/**
 * ローカル通知。手動承認待ちの件数と、タスクの完了・失敗を知らせる。
 * どれもタップでアプリを開くだけで、通知から承認はしない。
 */
class PendingNotifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                TASK_CHANNEL_ID,
                context.getString(R.string.notification_task_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_task_channel_description)
            },
        )
    }

    // canNotify() で通知の有効性と POST_NOTIFICATIONS を確認済み。Lint はヘルパー越しの判定を追えない。
    @SuppressLint("MissingPermission")
    fun update(count: Int, url: String? = null, alert: Boolean = false) {
        if (count <= 0) {
            cancel()
            return
        }
        if (!canNotify()) return
        val text = when {
            alert -> context.getString(R.string.notification_reminder_body, count)
            url.isNullOrBlank() -> context.getString(R.string.notification_body)
            else -> context.getString(R.string.notification_body_with_chat)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_approve)
            .setContentTitle(context.getString(R.string.notification_title, count))
            .setContentText(text)
            .setContentIntent(openAppIntent(PENDING_REQUEST, url))
            .setOnlyAlertOnce(!alert)
            .setAutoCancel(true)
            .setPriority(if (alert) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        if (alert) builder.setVibrate(longArrayOf(0, 250, 150, 250))
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build()) }
    }

    /**
     * タスクの完了・失敗を知らせる。[chat] は表示用の名前で、空なら Muse と表示する。
     * 同じチャットの同じ状態は [tag] で置き換えるので、連続で鳴り続けることはない。
     */
    @SuppressLint("MissingPermission")
    fun notifyTask(chat: String, completed: Boolean, tag: String) {
        if (!canNotify()) return
        val name = chat.trim().ifEmpty { context.getString(R.string.notification_task_unknown_chat) }
        val title = if (completed) {
            context.getString(R.string.notification_task_completed_title)
        } else {
            context.getString(R.string.notification_task_failed_title)
        }
        val text = context.getString(R.string.notification_task_body, name)
        val notification = NotificationCompat.Builder(context, TASK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_approve)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(TASK_REQUEST))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(tag, TASK_NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun cancel() {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun openAppIntent(requestCode: Int, url: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (!url.isNullOrBlank()) {
            intent.putExtra(EXTRA_OPEN_URL, url)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canNotify(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    companion object {
        const val CHANNEL_ID = "pending_approvals"
        const val TASK_CHANNEL_ID = "task_status"
        const val NOTIFICATION_ID = 1001
        const val TASK_NOTIFICATION_ID = 2001
        private const val PENDING_REQUEST = 0
        private const val TASK_REQUEST = 1

        /** 通知タップ時に開く Muse の URL（信頼済みオリジンのみ）。 */
        const val EXTRA_OPEN_URL = "com.tonbiattack.museautoapprove.EXTRA_OPEN_URL"
    }
}
