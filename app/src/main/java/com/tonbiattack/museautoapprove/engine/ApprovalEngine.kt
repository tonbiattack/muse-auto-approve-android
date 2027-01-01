package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalKind
import com.tonbiattack.museautoapprove.data.ApprovalLog
import com.tonbiattack.museautoapprove.data.LogResult
import java.util.UUID

/**
 * カード一覧を評価し、押してよいカードを決める。状態（直近のクリック、待機中の承認、
 * 「今回だけ」の指定）を持つので、呼び出し側は1つのインスタンスを使い回す。
 *
 * 暴走を防ぐため、1回の評価で押すのは最大1枚。加えて最小間隔・毎分の上限・
 * 同じ承認に対する再試行回数に制限をかける。
 */
class ApprovalEngine(
    private val clock: () -> Long = System::currentTimeMillis,
    initialHandled: Map<String, Long> = emptyMap(),
    private val onHandledChanged: (Map<String, Long>) -> Unit = {},
) {

    data class ClickCommand(val token: Int, val preferAlways: Boolean, val clickId: String)

    data class Outcome(
        val clicks: List<ClickCommand> = emptyList(),
        val expandToken: Int? = null,
        val pending: List<PendingApproval> = emptyList(),
        val logs: List<ApprovalLog> = emptyList(),
    )

    private val handledIds = HashMap<String, Long>()
    private val handledKeys = HashMap<String, Long>()

    /** プロセス再生成時に復元した記録。押した直後と同じ扱いにせず、長めに抑止する。 */
    private val restoredIds = HashSet<String>()
    private val restoredKeys = HashSet<String>()
    private val clickCounts = HashMap<String, Int>()
    private val recentClicks = ArrayList<Long>()
    private val waiting = LinkedHashMap<String, PendingApproval>()
    private val allowOnceKeys = HashSet<String>()
    private val plannedLogs = HashSet<String>()
    private var lastClickAt = 0L

    init {
        // プロセスが再生成されても、直前に押した承認を再度押さないようにする。
        handledIds.putAll(initialHandled)
        handledKeys.putAll(initialHandled)
        restoredIds.addAll(initialHandled.keys)
        restoredKeys.addAll(initialHandled.keys)
    }

    /** 手動承認待ちの1件に「今回だけ許可」を付ける。次の評価でクリック対象になる。 */
    fun allowOnce(key: String) {
        synchronized(this) { allowOnceKeys.add(key) }
    }

    /** 設定を切ったときや画面遷移時に、待機中の一覧だけ捨てる。 */
    fun clearPending() {
        synchronized(this) { waiting.clear() }
    }

    /** ページ遷移時など、文脈が変わったら状態を捨てる。押した記録だけは残す（二重承認の防止）。 */
    fun reset() {
        synchronized(this) {
            clickCounts.clear()
            recentClicks.clear()
            waiting.clear()
            allowOnceKeys.clear()
            plannedLogs.clear()
            lastClickAt = 0L
        }
    }

    /** 設定を初期化したときなど、押した記録も含めて消す。 */
    fun clearHandled() {
        synchronized(this) {
            handledIds.clear()
            handledKeys.clear()
            onHandledChanged(emptyMap())
        }
    }

    fun evaluate(cards: List<ApprovalCard>, settings: AppSettings, now: Long = clock()): Outcome {
        return synchronized(this) {
            // 自動承認がオフでも走査は続ける。押しはしないが、承認待ちと履歴には残して
            // 「何が起きているか」を確認できるようにする。
            recentClicks.removeAll { now - it >= WINDOW_MS }
            var budget = MAX_CLICKS_PER_WINDOW - recentClicks.size
            var canClick = now - lastClickAt >= MIN_CLICK_INTERVAL_MS
            val clicks = ArrayList<ClickCommand>()
            val logs = ArrayList<ApprovalLog>()
            var expandToken: Int? = null
            val nextWaiting = LinkedHashMap<String, PendingApproval>()
            val seen = HashSet<String>()

            for (card in cards) {
                val parsed = CardParser.parse(card.text, card.heading, card.policy, card.site)
                if (parsed.kind == ApprovalKind.UNKNOWN && parsed.title.isEmpty() && parsed.policy.isEmpty()) continue
                val key = parsed.key
                seen.add(key)
                if (recentlyHandled(card, key, now)) continue

                val once = allowOnceKeys.contains(key)
                // 背景バナーは本文に承認情報がなく政策判定できないため、展開だけは
                // 設定に従って先に行う。PR #26 の review 行展開は削除済み。
                if (card.preview && card.surface == "background") {
                    if (settings.enabled && !settings.emergencyStopped &&
                        settings.openBackground && expandToken == null && canClick) {
                        expandToken = card.token
                        lastClickAt = now
                        canClick = false
                    }
                    continue
                }
                val decision = when {
                    settings.emergencyStopped -> PolicyDecision.Manual(PolicyReason.EMERGENCY)
                    !settings.enabled && !once -> PolicyDecision.Manual(PolicyReason.DISABLED)
                    else -> ApprovalPolicy.decide(parsed, settings, once)
                }
                when (decision) {
                    is PolicyDecision.Auto -> {
                        if (card.preview) {
                            // 畳まれた承認は開くだけ。開いた結果は次の走査で本体として現れる。
                            if (settings.openBackground && expandToken == null && canClick) {
                                expandToken = card.token
                                lastClickAt = now
                                canClick = false
                            }
                            continue
                        }
                        val countKey = card.approvalId.ifEmpty { key }
                        val attempts = clickCounts[countKey] ?: 0
                        if (settings.dryRun) {
                            // 押さずに「押す予定だった」だけ残す。処理済みにはしないので、
                            // ドライランを切れば同じ承認をそのまま承認できる。
                            if (plannedLogs.add(countKey)) {
                                logs += ApprovalLog(
                                    id = UUID.randomUUID().toString(),
                                    ts = now,
                                    label = parsed.label,
                                    host = parsed.host,
                                    chat = parsed.chat,
                                    title = parsed.title,
                                    action = parsed.action,
                                    site = parsed.site,
                                    kind = parsed.kind,
                                    result = LogResult.PLANNED,
                                    selected = if (once) "once" else "",
                                    reason = decision.reason,
                                )
                            }
                            canClick = false
                            continue
                        }
                        if (attempts >= MAX_CLICKS_PER_APPROVAL) {
                            nextWaiting[key] = pendingOf(parsed, card, PolicyReason.RETRY_EXHAUSTED, waiting[key], now)
                            if (!waiting.containsKey(key)) {
                                logs += log(parsed, LogResult.BLOCKED, now, PolicyReason.RETRY_EXHAUSTED)
                            }
                            continue
                        }
                        if (!canClick || budget <= 0) {
                            nextWaiting[key] = pendingOf(parsed, card, PolicyReason.RATE_LIMITED, waiting[key], now)
                            continue
                        }

                        val logId = UUID.randomUUID().toString()
                        clicks += ClickCommand(card.token, settings.preferAlways && !once, logId)
                        logs += ApprovalLog(
                            id = logId,
                            ts = now,
                            label = parsed.label,
                            host = parsed.host,
                            chat = parsed.chat,
                            title = parsed.title,
                            action = parsed.action,
                            site = parsed.site,
                            kind = parsed.kind,
                            result = LogResult.ALLOWED,
                            selected = if (once) "once" else "",
                            reason = decision.reason,
                        )
                        if (once) allowOnceKeys.remove(key)
                        recordHandled(card, key, now)
                        clickCounts[countKey] = attempts + 1
                        recentClicks.add(now)
                        lastClickAt = now
                        budget -= 1
                        canClick = false
                    }

                    is PolicyDecision.Manual -> {
                        val previous = waiting[key]
                        nextWaiting[key] = pendingOf(parsed, card, decision.reason, previous, now)
                        if (previous == null) {
                            val blocked = decision.reason == PolicyReason.PURCHASE ||
                                decision.reason == PolicyReason.DESTRUCTIVE ||
                                decision.reason == PolicyReason.SENSITIVE
                            logs += log(
                                parsed,
                                if (blocked) LogResult.BLOCKED else LogResult.WAITING,
                                now,
                                decision.reason,
                            )
                        }
                    }
                }
            }

            for ((key, item) in waiting) {
                if (seen.contains(key)) continue
                logs += ApprovalLog(
                    ts = now,
                    label = item.label,
                    host = item.host,
                    chat = item.chat,
                    title = item.title,
                    action = item.action,
                    site = item.site,
                    kind = item.kind,
                    result = LogResult.HANDLED,
                    reason = item.reason,
                )
            }

            waiting.clear()
            waiting.putAll(nextWaiting)
            Outcome(
                clicks = clicks,
                expandToken = expandToken,
                pending = waiting.values.toList(),
                logs = logs,
            )
        }
    }

    private fun recentlyHandled(card: ApprovalCard, key: String, now: Long): Boolean {
        if (card.approvalId.isNotEmpty()) {
            val at = handledIds[card.approvalId] ?: return false
            val window = if (card.approvalId in restoredIds) RESTORED_TTL_MS else RETRY_AFTER_MS
            return now - at < window
        }
        val at = handledKeys[key] ?: return false
        val window = if (key in restoredKeys) RESTORED_TTL_MS else RETRY_AFTER_MS
        return now - at < window
    }

    private fun recordHandled(card: ApprovalCard, key: String, now: Long) {
        if (card.approvalId.isNotEmpty()) {
            handledIds[card.approvalId] = now
            restoredIds.remove(card.approvalId)
        }
        handledKeys[key] = now
        restoredKeys.remove(key)
        onHandledChanged(handledIds + handledKeys)
    }

    private fun pendingOf(
        parsed: ParsedCard,
        card: ApprovalCard,
        reason: PolicyReason,
        previous: PendingApproval?,
        now: Long,
    ): PendingApproval = PendingApproval(
        key = parsed.key,
        label = parsed.label,
        host = parsed.host,
        chat = parsed.chat,
        title = parsed.title,
        action = parsed.action,
        policy = parsed.policy,
        site = parsed.site,
        kind = parsed.kind,
        reason = reason,
        firstSeenAt = previous?.firstSeenAt ?: now,
        lastSeenAt = now,
        token = card.token,
        approvalId = card.approvalId,
        pageUrl = card.pageUrl,
    )

    private fun log(
        parsed: ParsedCard,
        result: LogResult,
        now: Long,
        reason: PolicyReason? = null,
    ): ApprovalLog = ApprovalLog(
        ts = now,
        label = parsed.label,
        host = parsed.host,
        chat = parsed.chat,
        title = parsed.title,
        action = parsed.action,
        site = parsed.site,
        kind = parsed.kind,
        result = result,
        reason = reason,
    )

    companion object {
        const val WINDOW_MS = 60_000L
        const val MAX_CLICKS_PER_WINDOW = 12
        const val MIN_CLICK_INTERVAL_MS = 700L
        const val MAX_CLICKS_PER_APPROVAL = 3
        const val RETRY_AFTER_MS = 5_000L

        /** 再起動をまたいで復元した記録を抑止する時間。HandledStore の保存期間と揃える。 */
        const val RESTORED_TTL_MS = 10 * 60_000L
    }
}
