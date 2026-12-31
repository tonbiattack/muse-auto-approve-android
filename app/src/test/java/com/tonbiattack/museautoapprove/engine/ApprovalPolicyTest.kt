package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.data.ActionRule
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalKind
import com.tonbiattack.museautoapprove.data.ApprovalMode
import com.tonbiattack.museautoapprove.data.ChatRule
import com.tonbiattack.museautoapprove.data.SiteRule
import org.junit.Assert.assertEquals
import org.junit.Test

class ApprovalPolicyTest {

    private val navigation = ParsedCard(
        host = "api.github.com",
        chat = "",
        title = "Open api.github.com",
        action = "",
        policy = "",
        site = "",
        kind = ApprovalKind.NAVIGATION,
    )

    private val upload = ParsedCard(
        host = "",
        chat = "",
        title = "Upload report.pdf",
        action = "",
        policy = CardParser.UPLOAD_POLICY,
        site = "github.com",
        kind = ApprovalKind.UPLOAD,
    )

    private fun settings(
        enabled: Boolean = true,
        mode: ApprovalMode = ApprovalMode.TRUSTED,
        includeActions: Boolean = false,
        emergency: Boolean = false,
        sites: List<SiteRule> = emptyList(),
        actions: List<ActionRule> = emptyList(),
        chats: List<ChatRule> = emptyList(),
    ) = AppSettings(
        enabled = enabled,
        mode = mode,
        includeActions = includeActions,
        emergencyStopped = emergency,
        trustedSites = sites,
        trustedActions = actions,
        trustedChats = chats,
    )

    @Test
    fun disabled_and_emergency_stop_override_everything() {
        assertEquals(
            PolicyDecision.Manual(PolicyReason.DISABLED),
            ApprovalPolicy.decide(navigation, settings(enabled = false, mode = ApprovalMode.ALL), allowOnce = false),
        )
        assertEquals(
            PolicyDecision.Manual(PolicyReason.EMERGENCY),
            ApprovalPolicy.decide(navigation, settings(emergency = true, mode = ApprovalMode.ALL), allowOnce = false),
        )
    }

    @Test
    fun allow_once_is_honoured_even_when_disabled() {
        assertEquals(
            PolicyDecision.Auto(PolicyReason.ALLOWED_ONCE),
            ApprovalPolicy.decide(navigation, settings(), allowOnce = true),
        )
        assertEquals(
            PolicyDecision.Auto(PolicyReason.ALLOWED_ONCE),
            ApprovalPolicy.decide(navigation, settings(enabled = false), allowOnce = true),
        )
        assertEquals(
            PolicyDecision.Manual(PolicyReason.DISABLED),
            ApprovalPolicy.decide(navigation, settings(enabled = false), allowOnce = false),
        )
    }

    @Test
    fun purchases_are_never_automated() {
        val purchase = ParsedCard(
            host = "",
            chat = "",
            title = "Check out",
            action = "Check out",
            policy = "",
            site = "",
            kind = ApprovalKind.ACTION,
        )

        assertEquals(
            PolicyDecision.Manual(PolicyReason.PURCHASE),
            ApprovalPolicy.decide(purchase, settings(mode = ApprovalMode.ALL, includeActions = true), false),
        )
    }

    @Test
    fun destructive_actions_are_never_automated() {
        val destructive = ParsedCard(
            host = "",
            chat = "",
            title = "Delete project",
            action = "Delete project",
            policy = "",
            site = "",
            kind = ApprovalKind.ACTION,
        )

        assertEquals(
            PolicyDecision.Manual(PolicyReason.DESTRUCTIVE),
            ApprovalPolicy.decide(destructive, settings(mode = ApprovalMode.ALL, includeActions = true), false),
        )
    }

    @Test
    fun a_trusted_chat_is_approved_even_for_unknown_hosts() {
        val card = navigation.copy(chat = "Daily", host = "example.com")

        assertEquals(
            PolicyDecision.Auto(PolicyReason.TRUSTED_CHAT),
            ApprovalPolicy.decide(card, settings(chats = listOf(ChatRule(name = "Daily"))), false),
        )
    }

    @Test
    fun a_trusted_site_approves_navigation_and_honours_subdomains() {
        val withSubdomains = settings(sites = listOf(SiteRule(host = "github.com", includeSubdomains = true)))
        assertEquals(
            PolicyDecision.Auto(PolicyReason.TRUSTED_SITE),
            ApprovalPolicy.decide(navigation, withSubdomains, false),
        )

        val exactOnly = settings(sites = listOf(SiteRule(host = "github.com")))
        assertEquals(
            PolicyDecision.Manual(PolicyReason.UNTRUSTED),
            ApprovalPolicy.decide(navigation, exactOnly, false),
        )
    }

    @Test
    fun mode_all_approves_navigation() {
        assertEquals(
            PolicyDecision.Auto(PolicyReason.MODE_ALL),
            ApprovalPolicy.decide(navigation, settings(mode = ApprovalMode.ALL), false),
        )
    }

    @Test
    fun uploads_need_an_action_rule_with_a_destination_site() {
        val trusted = settings(
            actions = listOf(ActionRule(policy = CardParser.UPLOAD_POLICY, site = "github.com")),
        )
        assertEquals(PolicyDecision.Auto(PolicyReason.TRUSTED_ACTION), ApprovalPolicy.decide(upload, trusted, false))

        // 宛先サイトの無いルールではアップロードを許可しない。
        val noSite = settings(actions = listOf(ActionRule(policy = CardParser.UPLOAD_POLICY)))
        assertEquals(PolicyDecision.Manual(PolicyReason.UNTRUSTED), ApprovalPolicy.decide(upload, noSite, false))
    }

    @Test
    fun mode_all_approves_uploads_only_when_actions_are_included() {
        assertEquals(
            PolicyDecision.Manual(PolicyReason.UNTRUSTED),
            ApprovalPolicy.decide(upload, settings(mode = ApprovalMode.ALL), false),
        )
        assertEquals(
            PolicyDecision.Auto(PolicyReason.MODE_ALL),
            ApprovalPolicy.decide(upload, settings(mode = ApprovalMode.ALL, includeActions = true), false),
        )
    }

    @Test
    fun action_rules_match_by_title_and_need_no_site_for_non_uploads() {
        val card = ParsedCard(
            host = "",
            chat = "",
            title = "Run tests",
            action = "Run tests",
            policy = "connector.terminal.run",
            site = "",
            kind = ApprovalKind.ACTION,
        )
        val trusted = settings(actions = listOf(ActionRule(title = "Run tests")))

        assertEquals(PolicyDecision.Auto(PolicyReason.TRUSTED_ACTION), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun allow_once_overrides_the_disabled_switch() {
        val nav = ParsedCard(
            host = "example.com",
            chat = "",
            title = "Open example.com",
            action = "",
            policy = "",
            site = "",
            kind = ApprovalKind.NAVIGATION,
        )

        assertEquals(
            PolicyDecision.Auto(PolicyReason.ALLOWED_ONCE),
            ApprovalPolicy.decide(nav, settings().copy(enabled = false), true),
        )
    }

    @Test
    fun unknown_cards_are_manual() {
        val unknown = ParsedCard(
            host = "",
            chat = "",
            title = "Something",
            action = "Something",
            policy = "",
            site = "",
            kind = ApprovalKind.UNKNOWN,
        )

        assertEquals(
            PolicyDecision.Manual(PolicyReason.UNKNOWN),
            ApprovalPolicy.decide(unknown, settings(mode = ApprovalMode.ALL, includeActions = true), false),
        )
    }

    @Test
    fun a_trusted_chat_does_not_approve_unknown_cards() {
        val unknown = ParsedCard(
            host = "",
            chat = "Daily",
            title = "Something",
            action = "Something",
            policy = "",
            site = "",
            kind = ApprovalKind.UNKNOWN,
        )

        assertEquals(
            PolicyDecision.Manual(PolicyReason.UNKNOWN),
            ApprovalPolicy.decide(unknown, settings(chats = listOf(ChatRule(name = "Daily")), mode = ApprovalMode.ALL), false),
        )
    }

    @Test
    fun trusted_chat_and_mode_all_do_not_approve_purchases_even_with_a_host() {
        val purchase = ParsedCard(
            host = "shop.example.com",
            chat = "Daily",
            title = "Check out",
            action = "",
            policy = "",
            site = "",
            kind = ApprovalKind.NAVIGATION,
        )
        val trusted = settings(chats = listOf(ChatRule(name = "Daily")), mode = ApprovalMode.ALL)

        assertEquals(PolicyDecision.Manual(PolicyReason.PURCHASE), ApprovalPolicy.decide(purchase, trusted, false))
    }

    @Test
    fun trusted_chat_does_not_approve_destructive_actions() {
        val destructive = ParsedCard(
            host = "example.com",
            chat = "Daily",
            title = "Delete project",
            action = "Delete project",
            policy = "",
            site = "",
            kind = ApprovalKind.ACTION,
        )

        assertEquals(
            PolicyDecision.Manual(PolicyReason.DESTRUCTIVE),
            ApprovalPolicy.decide(destructive, settings(chats = listOf(ChatRule(name = "Daily"))), false),
        )
    }

    @Test
    fun allow_once_is_still_honoured_for_purchases() {
        val purchase = ParsedCard(
            host = "",
            chat = "",
            title = "Check out",
            action = "Check out",
            policy = "",
            site = "",
            kind = ApprovalKind.ACTION,
        )

        assertEquals(
            PolicyDecision.Auto(PolicyReason.ALLOWED_ONCE),
            ApprovalPolicy.decide(purchase, settings(), allowOnce = true),
        )
    }

    @Test
    fun sensitive_operations_are_manual_even_in_all_mode() {
        val card = ParsedCard(
            host = "",
            chat = "Daily",
            title = "Send the API key",
            action = "Send the API key",
            policy = "connector.slack.post",
            site = "",
            kind = ApprovalKind.ACTION,
        )
        val trusted = settings(
            mode = ApprovalMode.ALL,
            includeActions = true,
            chats = listOf(ChatRule(name = "Daily")),
            actions = listOf(ActionRule(title = "Send the API key")),
        )

        assertEquals(PolicyDecision.Manual(PolicyReason.SENSITIVE), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun risky_words_hidden_in_the_body_or_action_are_not_bypassed_by_a_safe_title() {
        val card = navigation.copy(
            title = "Open report",
            action = "Open report",
            body = "This will delete the production database",
        )
        val trusted = settings(
            mode = ApprovalMode.ALL,
            chats = listOf(ChatRule(name = "Daily")),
            sites = listOf(SiteRule(host = "api.github.com")),
        )

        assertEquals(PolicyDecision.Manual(PolicyReason.DESTRUCTIVE), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun missing_information_is_manual_regardless_of_trusted_settings() {
        val card = navigation.copy(host = "", chat = "Daily", missingInfo = true)
        val trusted = settings(
            mode = ApprovalMode.ALL,
            chats = listOf(ChatRule(name = "Daily")),
            sites = listOf(SiteRule(host = "github.com", includeSubdomains = true)),
        )

        assertEquals(PolicyDecision.Manual(PolicyReason.INSUFFICIENT), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun contradictory_cards_are_manual_regardless_of_trusted_settings() {
        val card = navigation.copy(chat = "Daily", ambiguous = true)
        val trusted = settings(
            mode = ApprovalMode.ALL,
            chats = listOf(ChatRule(name = "Daily")),
            sites = listOf(SiteRule(host = "api.github.com")),
        )

        assertEquals(PolicyDecision.Manual(PolicyReason.AMBIGUOUS), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun trusted_chat_does_not_approve_an_upload_without_a_destination() {
        val card = upload.copy(site = "", chat = "Daily")
        val trusted = settings(chats = listOf(ChatRule(name = "Daily")))

        assertEquals(PolicyDecision.Manual(PolicyReason.INSUFFICIENT), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun trusted_chat_does_not_approve_an_action_without_a_policy() {
        val card = ParsedCard(
            host = "",
            chat = "Daily",
            title = "Run tests",
            action = "Run tests",
            policy = "",
            site = "",
            kind = ApprovalKind.ACTION,
        )
        val trusted = settings(chats = listOf(ChatRule(name = "Daily")))

        assertEquals(PolicyDecision.Manual(PolicyReason.INSUFFICIENT), ApprovalPolicy.decide(card, trusted, false))
    }

    @Test
    fun a_site_rule_never_approves_non_navigation_cards() {
        val trusted = settings(sites = listOf(SiteRule(host = "github.com")))
        val card = upload.copy(host = "github.com")

        assertEquals(PolicyDecision.Manual(PolicyReason.UNTRUSTED), ApprovalPolicy.decide(card, trusted, false))
    }
}
