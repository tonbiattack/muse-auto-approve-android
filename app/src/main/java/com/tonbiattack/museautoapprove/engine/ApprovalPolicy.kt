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

        // fail-closed: 危険な操作・根拠が足りないカード・判定が矛盾するカードは、
        // ホストの有無や信頼設定（チャット・サイト・ALL モード）に関係なく自動承認しない。
        // 判定に使うのは見出し・操作名・本文のすべて。見出しだけ書き換えても素通りしないようにする。
        val inspected = listOf(card.title, card.action, card.body)
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        if (Patterns.PURCHASE.containsMatchIn(inspected)) {
            return PolicyDecision.Manual(PolicyReason.PURCHASE)
        }
        if (Patterns.DESTRUCTIVE.containsMatchIn(inspected)) {
            return PolicyDecision.Manual(PolicyReason.DESTRUCTIVE)
        }
        if (Patterns.SENSITIVE.containsMatchIn(inspected)) {
            return PolicyDecision.Manual(PolicyReason.SENSITIVE)
        }
        if (card.ambiguous) {
            return PolicyDecision.Manual(PolicyReason.AMBIGUOUS)
        }
        if (card.missingInfo) {
            return PolicyDecision.Manual(PolicyReason.INSUFFICIENT)
        }
        // 未知のカードは、信頼済みチャットのカードでも自動承認しない。
        if (card.kind == ApprovalKind.UNKNOWN) {
            return PolicyDecision.Manual(PolicyReason.UNKNOWN)
        }
        // 種類ごとの必須情報が揃わないカードも、信頼済みチャットの対象にしない。
        if (!hasRequiredInfo(card)) {
            return PolicyDecision.Manual(PolicyReason.INSUFFICIENT)
        }
        // 信頼済みチャットは、種類と必須情報が揃ったカードにだけ適用する。
        if (card.chat.isNotEmpty() && settings.trustedChats.any { it.enabled && it.name == card.chat }) {
            return PolicyDecision.Auto(PolicyReason.TRUSTED_CHAT)
        }

        return when (card.kind) {
            ApprovalKind.NAVIGATION -> when {
                card.host.isEmpty() -> PolicyDecision.Manual(PolicyReason.INSUFFICIENT)
                siteRule(settings, card) != null -> PolicyDecision.Auto(PolicyReason.TRUSTED_SITE)
                settings.mode == ApprovalMode.ALL -> PolicyDecision.Auto(PolicyReason.MODE_ALL)
                else -> PolicyDecision.Manual(PolicyReason.UNTRUSTED)
            }

            ApprovalKind.UPLOAD, ApprovalKind.ACTION -> when {
                card.kind == ApprovalKind.UPLOAD &&
                    (card.site.isEmpty() || card.policy != CardParser.UPLOAD_POLICY) ->
                    PolicyDecision.Manual(PolicyReason.INSUFFICIENT)
                card.kind == ApprovalKind.ACTION &&
                    (card.policy.isEmpty() || card.action.isEmpty()) ->
                    PolicyDecision.Manual(PolicyReason.INSUFFICIENT)
                actionRule(settings, card) != null -> PolicyDecision.Auto(PolicyReason.TRUSTED_ACTION)
                settings.mode == ApprovalMode.ALL && settings.includeActions -> PolicyDecision.Auto(PolicyReason.MODE_ALL)
                else -> PolicyDecision.Manual(PolicyReason.UNTRUSTED)
            }

            ApprovalKind.UNKNOWN -> PolicyDecision.Manual(PolicyReason.UNKNOWN)
        }
    }

    private fun hasRequiredInfo(card: ParsedCard): Boolean = when (card.kind) {
        ApprovalKind.NAVIGATION -> card.host.isNotEmpty()
        ApprovalKind.UPLOAD -> card.site.isNotEmpty() && card.policy == CardParser.UPLOAD_POLICY
        ApprovalKind.ACTION -> card.policy.isNotEmpty() && card.action.isNotEmpty()
        ApprovalKind.UNKNOWN -> false
    }

    fun siteRule(settings: AppSettings, card: ParsedCard): SiteRule? {
        if (card.kind != ApprovalKind.NAVIGATION || card.host.isEmpty()) return null
        return settings.trustedSites.firstOrNull { rule ->
            rule.enabled &&
                (rule.chats.isEmpty() || card.chat in rule.chats) &&
                Hosts.matches(rule.host, rule.includeSubdomains, card.host)
        }
    }

    fun actionRule(settings: AppSettings, card: ParsedCard): ActionRule? {
        if (card.kind == ApprovalKind.UNKNOWN) return null
        if (card.kind == ApprovalKind.UPLOAD &&
            (card.site.isEmpty() || card.policy != CardParser.UPLOAD_POLICY)
        ) {
            return null
        }
        if (card.kind == ApprovalKind.ACTION && (card.policy.isEmpty() || card.action.isEmpty())) {
            return null
        }
        return settings.trustedActions.firstOrNull { rule ->
            if (!rule.enabled) return@firstOrNull false
            if (rule.chats.isNotEmpty() && card.chat !in rule.chats) return@firstOrNull false
            if (!siteCovers(rule, card)) return@firstOrNull false
            val policyMatches = rule.policy.isNotEmpty() &&
                (rule.policy == card.policy || (card.kind == ApprovalKind.UPLOAD && rule.policy == CardParser.UPLOAD_POLICY))
            val titleMatches = rule.title.isNotEmpty() && rule.title == card.action
            policyMatches || titleMatches
        }
    }

    /**
     * アップロードのルールは宛先サイトを必須にする。それ以外のアクションは、
     * ルールにサイト指定が無ければどのサイトでも一致する。
     */
    private fun siteCovers(rule: ActionRule, card: ParsedCard): Boolean {
        if (card.kind == ApprovalKind.UPLOAD) {
            return card.site.isNotEmpty() &&
                rule.site.isNotEmpty() &&
                Hosts.matches(rule.site, rule.includeSubdomains, card.site)
        }
        if (rule.site.isEmpty()) return true
        return card.site.isNotEmpty() && Hosts.matches(rule.site, rule.includeSubdomains, card.site)
    }
}
