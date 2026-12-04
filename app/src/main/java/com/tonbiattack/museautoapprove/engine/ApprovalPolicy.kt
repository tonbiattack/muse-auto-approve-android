package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.core.Hosts
import com.tonbiattack.museautoapprove.data.ActionRule
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalKind
import com.tonbiattack.museautoapprove.data.ApprovalMode
import com.tonbiattack.museautoapprove.data.SiteRule

/**
 * 1枚のカードを自動承認してよいか決める。純粋関数なのでテストしやすい。
 *
 * 参考実装より厳しくしている点:
 * - 購入・決済は信頼設定に関係なく自動承認しない（「今回だけ」の指定だけ受け付ける）。
 * - 削除・上書きなどの破壊的操作も自動承認しない。ユーザーが自分で押す。
 * - 未知のカードは常に手動。
 */
object ApprovalPolicy {

    fun decide(card: ParsedCard, settings: AppSettings, allowOnce: Boolean): PolicyDecision {
        if (settings.emergencyStopped) return PolicyDecision.Manual(PolicyReason.EMERGENCY)
        // 「今回だけ許可」はユーザーがその場で押した明示の意思表示なので、
        // 自動承認がオフでも購入・破壊的操作でも実行する。
        if (allowOnce) return PolicyDecision.Auto(PolicyReason.ALLOWED_ONCE)
        if (!settings.enabled) return PolicyDecision.Manual(PolicyReason.DISABLED)

        val headline = card.title.ifEmpty { card.action }
        // 購入・破壊的操作は、ホストの有無や信頼設定（チャット・サイト・ALL モード）に関係なく自動承認しない。
        // 遷移先が決済ページというだけのカードもここで止まるが、安全側に倒す。
        if (Patterns.PURCHASE.containsMatchIn(headline)) {
            return PolicyDecision.Manual(PolicyReason.PURCHASE)
        }
        if (Patterns.DESTRUCTIVE.containsMatchIn(headline)) {
            return PolicyDecision.Manual(PolicyReason.DESTRUCTIVE)
        }
        // 未知のカードは、信頼済みチャットのカードでも自動承認しない。
        if (card.kind == ApprovalKind.UNKNOWN) {
            return PolicyDecision.Manual(PolicyReason.UNKNOWN)
        }
        if (card.chat.isNotEmpty() && settings.trustedChats.any { it.enabled && it.name == card.chat }) {
            return PolicyDecision.Auto(PolicyReason.TRUSTED_CHAT)
        }

        return when (card.kind) {
            ApprovalKind.NAVIGATION -> when {
                siteRule(settings, card) != null -> PolicyDecision.Auto(PolicyReason.TRUSTED_SITE)
                settings.mode == ApprovalMode.ALL -> PolicyDecision.Auto(PolicyReason.MODE_ALL)
                else -> PolicyDecision.Manual(PolicyReason.UNTRUSTED)
            }

            ApprovalKind.UPLOAD, ApprovalKind.ACTION -> when {
                actionRule(settings, card) != null -> PolicyDecision.Auto(PolicyReason.TRUSTED_ACTION)
                settings.mode == ApprovalMode.ALL && settings.includeActions -> PolicyDecision.Auto(PolicyReason.MODE_ALL)
                else -> PolicyDecision.Manual(PolicyReason.UNTRUSTED)
            }

            ApprovalKind.UNKNOWN -> PolicyDecision.Manual(PolicyReason.UNKNOWN)
        }
    }

    fun siteRule(settings: AppSettings, card: ParsedCard): SiteRule? = settings.trustedSites.firstOrNull { rule ->
        rule.enabled &&
            (rule.chats.isEmpty() || card.chat in rule.chats) &&
            Hosts.matches(rule.host, rule.includeSubdomains, card.host)
    }

    fun actionRule(settings: AppSettings, card: ParsedCard): ActionRule? = settings.trustedActions.firstOrNull { rule ->
        if (!rule.enabled) return@firstOrNull false
        if (rule.chats.isNotEmpty() && card.chat !in rule.chats) return@firstOrNull false
        if (!siteCovers(rule, card)) return@firstOrNull false
        val policyMatches = rule.policy.isNotEmpty() &&
            (rule.policy == card.policy || (card.kind == ApprovalKind.UPLOAD && rule.policy == CardParser.UPLOAD_POLICY))
        val titleMatches = rule.title.isNotEmpty() && rule.title == card.action
        policyMatches || titleMatches
    }

    /**
     * アップロードのルールは宛先サイトを必須にする。それ以外のアクションは、
     * ルールにサイト指定が無ければどのサイトでも一致する。
     */
    private fun siteCovers(rule: ActionRule, card: ParsedCard): Boolean {
        if (card.kind == ApprovalKind.UPLOAD) {
            return rule.site.isNotEmpty() && Hosts.matches(rule.site, rule.includeSubdomains, card.site)
        }
        if (rule.site.isEmpty()) return true
        return Hosts.matches(rule.site, rule.includeSubdomains, card.site)
    }
}
