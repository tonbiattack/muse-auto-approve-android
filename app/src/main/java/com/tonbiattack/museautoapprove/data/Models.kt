package com.tonbiattack.museautoapprove.data

import com.tonbiattack.museautoapprove.core.Hosts
import com.tonbiattack.museautoapprove.engine.PolicyReason
import kotlinx.serialization.Serializable
import java.util.UUID

private fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

private const val MAX_RULES = 200
private const val MAX_CHATS = 100
private const val MAX_OBSERVED_CHATS = 50

@Serializable
data class SiteRule(
    val id: String = newId(),
    val host: String,
    val includeSubdomains: Boolean = false,
    val chats: List<String> = emptyList(),
    val enabled: Boolean = true,
)

@Serializable
data class ActionRule(
    val id: String = newId(),
    val title: String = "",
    val policy: String = "",
    val site: String = "",
    val includeSubdomains: Boolean = false,
    val chats: List<String> = emptyList(),
    val enabled: Boolean = true,
)

@Serializable
data class ChatRule(
    val id: String = newId(),
    val name: String,
    val enabled: Boolean = true,
)

@Serializable
enum class ApprovalMode { TRUSTED, ALL }

/**
 * アプリの設定。既定は「自動承認オフ」。保存・読み込み時に [normalized] を通す。
 */
@Serializable
data class AppSettings(
    val enabled: Boolean = false,
    val mode: ApprovalMode = ApprovalMode.TRUSTED,
    val includeActions: Boolean = false,
    /** 押さずに「押す予定だった」記録だけを残す。信頼ルールを組む間の確認用。 */
    val dryRun: Boolean = false,
    val preferAlways: Boolean = true,
    val openBackground: Boolean = true,
    val notifyPending: Boolean = true,
    /** 承認待ちが残っている間、一定間隔で通知し直す。 */
    val remindRepeatedly: Boolean = true,
    /** 監視中だけ画面を消灯させない。失敗しても既定はオフ。 */
    val keepScreenOn: Boolean = false,
    /** タスク完了の通知。Muse の内部状態に依存する実験的な検出のため既定はオフ。 */
    val notifyCompleted: Boolean = false,
    /** タスク失敗の通知。同上。 */
    val notifyFailed: Boolean = false,
    val language: String = "auto",
    /**
     * 公式Museアプリ（com.facebook.aura）の画面をAccessibilityServiceで読み取り、
     * 承認待ちを通知する。承認ボタンは押さない。既定はオフ。
     */
    val officialDetectionEnabled: Boolean = false,
    val emergencyStopped: Boolean = false,
    val riskAccepted: Boolean = false,
    val trustedSites: List<SiteRule> = emptyList(),
    val trustedActions: List<ActionRule> = emptyList(),
    val trustedChats: List<ChatRule> = emptyList(),
    val observedChats: List<String> = emptyList(),
) {
    /** 判定が止まっている状態か。 */
    val paused: Boolean get() = !enabled || emergencyStopped
}

@Serializable
enum class ApprovalKind { NAVIGATION, UPLOAD, ACTION, UNKNOWN }

@Serializable
enum class LogResult {
    ALLOWED,
    /** ドライラン: 条件を満たしたので押す予定だった（実際には押していない）。 */
    PLANNED,
    WAITING,
    BLOCKED,
    HANDLED,
    FAILED,
}

/** 承認履歴の1件。端末内にだけ保存する。 */
@Serializable
data class ApprovalLog(
    val id: String = newId(),
    val ts: Long = 0L,
    val label: String = "",
    val host: String = "",
    val chat: String = "",
    val title: String = "",
    val action: String = "",
    val site: String = "",
    val kind: ApprovalKind = ApprovalKind.UNKNOWN,
    val result: LogResult = LogResult.WAITING,
    val selected: String = "",
    /** 自動承認・手動確認に回した理由。古い履歴には無いので null 許容。 */
    val reason: PolicyReason? = null,
)

/** 入力値の正規化。壊れた設定や古い設定を読み込んでも安全に動かすための処理。 */
fun AppSettings.normalized(): AppSettings {
    val sites = trustedSites.mapNotNull { rule ->
        val host = Hosts.normalize(rule.host)
        if (host.isEmpty()) {
            null
        } else {
            rule.copy(
                host = host,
                chats = rule.chats.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            )
        }
    }.distinctBy { it.host }.take(MAX_RULES)

    val actions = trustedActions.mapNotNull { rule ->
        val title = rule.title.trim().take(120)
        val policy = rule.policy.trim().take(200)
        if (title.isEmpty() && policy.isEmpty()) {
            null
        } else {
            rule.copy(
                title = title,
                policy = policy,
                site = Hosts.normalize(rule.site),
                chats = rule.chats.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            )
        }
    }.take(MAX_RULES)

    val chats = trustedChats.mapNotNull { rule ->
        val name = rule.name.trim()
        if (name.isEmpty()) null else rule.copy(name = name)
    }.distinctBy { it.name }.take(MAX_CHATS)

    return copy(
        language = if (language in SUPPORTED_LANGUAGES) language else "auto",
        trustedSites = sites,
        trustedActions = actions,
        trustedChats = chats,
        observedChats = observedChats.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_OBSERVED_CHATS),
    )
}

val SUPPORTED_LANGUAGES = setOf("auto", "ja", "en")
