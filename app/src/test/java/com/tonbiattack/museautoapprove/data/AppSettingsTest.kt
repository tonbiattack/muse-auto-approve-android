package com.tonbiattack.museautoapprove.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {

    @Test
    fun normalized_cleans_site_hosts_and_drops_invalid_ones() {
        val settings = AppSettings(
            trustedSites = listOf(
                SiteRule(host = " HTTPS://GitHub.com/acme "),
                SiteRule(host = "*.muse.ai", includeSubdomains = true),
                SiteRule(host = "not a host"),
                SiteRule(host = "github.com", chats = listOf(" chat ", "chat", "")),
            ),
        ).normalized()

        assertEquals(2, settings.trustedSites.size)
        assertEquals("github.com", settings.trustedSites[0].host)
        // 同じホストは最初の1件だけ残す。最初のルールに chats は無いので空のまま。
        assertEquals(emptyList<String>(), settings.trustedSites[0].chats)
        assertEquals("muse.ai", settings.trustedSites[1].host)
    }

    @Test
    fun normalized_drops_action_rules_without_title_or_policy() {
        val settings = AppSettings(
            trustedActions = listOf(
                ActionRule(title = "", policy = ""),
                ActionRule(title = "  Run tests  ", site = " HTTPS://GitHub.com "),
            ),
        ).normalized()

        assertEquals(1, settings.trustedActions.size)
        assertEquals("Run tests", settings.trustedActions[0].title)
        assertEquals("github.com", settings.trustedActions[0].site)
    }

    @Test
    fun normalized_deduplicates_chats_and_validates_language() {
        val settings = AppSettings(
            trustedChats = listOf(ChatRule(name = " Daily "), ChatRule(name = "Daily"), ChatRule(name = " ")),
            language = "fr",
            observedChats = listOf("A", " A ", ""),
        ).normalized()

        assertEquals(1, settings.trustedChats.size)
        assertEquals("Daily", settings.trustedChats[0].name)
        assertEquals("auto", settings.language)
        assertEquals(listOf("A"), settings.observedChats)
    }

    @Test
    fun normalized_keeps_supported_language() {
        assertEquals("ja", AppSettings(language = "ja").normalized().language)
        assertEquals("en", AppSettings(language = "en").normalized().language)
    }
}
