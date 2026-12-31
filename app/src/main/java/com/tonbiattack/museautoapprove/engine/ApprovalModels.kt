package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.core.Hosts
import com.tonbiattack.museautoapprove.data.ApprovalKind
import kotlinx.serialization.Serializable

/** 画面から集めた承認カード1枚。 */
data class ApprovalCard(
    val token: Int,
    val text: String = "",
    val heading: String = "",
    val policy: String = "",
    val site: String = "",
    val approvalId: String = "",
    val surface: String = "",
    val preview: Boolean = false,
    val hasAlways: Boolean = false,
    val hasOnce: Boolean = false,
    val pageUrl: String = "",
)

/**
 * カードの本文から取り出した判定用の情報。
 *
 * [host] は「サイトへのアクセス」カードだけ入る。それ以外は [action]（＝タイトル）か
 * [policy]（muse の権限種類）で同一性を判断する。
 */
data class ParsedCard(
    val host: String,
    val chat: String,
    val title: String,
    val action: String,
    val policy: String,
    val site: String,
    val kind: ApprovalKind,
    /** 判定に使う本文。危険な操作の確認に使う。 */
    val body: String = "",
    /** 承認の種類や宛先が足りず、自動承認の根拠として不十分。 */
    val missingInfo: Boolean = false,
    /** 複数の種類・宛先が同時に現れ、どれを承認するか一意に決められない。 */
    val ambiguous: Boolean = false,
) {
    /** 同じ承認を指すための主語。 */
    val subject: String get() = host.ifEmpty { policy.ifEmpty { action } }

    /** 承認の同一性キー。承認IDが取れないカードの重複クリック防止に使う。 */
    val key: String get() = if (site.isNotEmpty()) "$subject@$site|$chat" else "$subject|$chat"

    /** 履歴や一覧に出す名前。アップロードは UI 側で site を使う。 */
    val label: String get() = host.ifEmpty { action.ifEmpty { title } }
}

data class PendingApproval(
    val key: String,
    val label: String,
    val host: String,
    val chat: String,
    val title: String,
    val action: String,
    val policy: String,
    val site: String,
    val kind: ApprovalKind,
    val reason: PolicyReason,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val token: Int,
    val approvalId: String,
    /** 検出時のページ URL。通知から対象チャットへ戻るために使う。 */
    val pageUrl: String = "",
)

/** 自動承認しなかった理由。手動承認待ちの説明に使う。 */
@Serializable
enum class PolicyReason {
    ALLOWED_ONCE,
    TRUSTED_CHAT,
    TRUSTED_SITE,
    TRUSTED_ACTION,
    MODE_ALL,
    DISABLED,
    EMERGENCY,
    PURCHASE,
    DESTRUCTIVE,
    SENSITIVE,
    UNTRUSTED,
    UNKNOWN,
    INSUFFICIENT,
    AMBIGUOUS,
    RATE_LIMITED,
    RETRY_EXHAUSTED,
}

sealed interface PolicyDecision {
    data class Auto(val reason: PolicyReason) : PolicyDecision
    data class Manual(val reason: PolicyReason) : PolicyDecision
}
