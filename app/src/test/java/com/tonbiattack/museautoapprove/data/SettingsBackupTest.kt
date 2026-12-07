package com.tonbiattack.museautoapprove.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {

    private val settings = AppSettings(
        enabled = true,
        mode = ApprovalMode.ALL,
        trustedSites = listOf(
            SiteRule(host = "HTTPS://GitHub.com/path", includeSubdomains = true),
            SiteRule(host = "bad host"),
        ),
        trustedActions = listOf(ActionRule(title = "Upload report", site = "https://github.com")),
        trustedChats = listOf(ChatRule(name = " Daily Report ")),
        observedChats = listOf("Daily Report", "Other"),
        language = "ja",
    )

    @Test
    fun round_trip_keeps_rules_and_normalizes_hosts() {
        val restored = SettingsBackup.decode(SettingsBackup.encode(settings, now = 1_000L))

        assertNotNull(restored)
        val value = restored!!
        assertTrue(value.enabled)
        assertEquals(ApprovalMode.ALL, value.mode)
        assertEquals(listOf("github.com"), value.trustedSites.map { it.host })
        assertEquals("github.com", value.trustedActions.single().site)
        assertEquals(listOf("Daily Report"), value.trustedChats.map { it.name })
        assertEquals(listOf("Daily Report", "Other"), value.observedChats)
        assertEquals("ja", value.language)
    }

    @Test
    fun rejects_a_file_from_another_app() {
        assertNull(SettingsBackup.decode("""{"format":"something-else","settings":{}}"""))
        assertNull(SettingsBackup.decode("not json"))
        assertNull(SettingsBackup.decode(""))
    }

    @Test
    fun rejects_a_newer_format_version() {
        val newer = SettingsBackup.encode(settings)
            .replace("\"version\": ${SettingsBackup.VERSION}", "\"version\": 99")
        assertNull(SettingsBackup.decode(newer))
    }

    @Test
    fun rejects_oversized_input_without_parsing() {
        assertNull(SettingsBackup.decode("x".repeat(SettingsBackup.MAX_BYTES + 1)))
    }
}
