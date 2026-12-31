package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.data.ApprovalKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardParserTest {

    @Test
    fun parses_a_navigation_card() {
        val parsed = CardParser.parse("Allow access to github.com?", null, null, null)

        assertEquals("github.com", parsed.host)
        assertEquals(ApprovalKind.NAVIGATION, parsed.kind)
        assertEquals("", parsed.action)
        assertEquals("", parsed.policy)
        assertTrue(parsed.key.startsWith("github.com|"))
    }

    @Test
    fun heading_wins_over_body_for_the_title() {
        val parsed = CardParser.parse("body text with no question", "Open example.com", null, null)

        assertEquals("Open example.com", parsed.title)
        assertEquals("example.com", parsed.host)
    }

    @Test
    fun extracts_the_chat_name_from_japanese_text_without_guessing_the_kind() {
        val parsed = CardParser.parse("このタスクは「毎朝のレポート」から実行されました。", null, null, null)

        assertEquals("毎朝のレポート", parsed.chat)
        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
    }

    @Test
    fun extracts_the_chat_name_from_english_text() {
        val parsed = CardParser.parse("This task is from the chat \"Daily Report\".", null, null, null)

        assertEquals("Daily Report", parsed.chat)
    }

    @Test
    fun parses_an_upload_card_from_the_policy_and_site() {
        val parsed = CardParser.parse(
            "Upload report.pdf to github.com",
            null,
            CardParser.UPLOAD_POLICY,
            "https://github.com/acme/repo",
        )

        assertEquals("", parsed.host)
        assertEquals(ApprovalKind.UPLOAD, parsed.kind)
        assertEquals("github.com", parsed.site)
        assertEquals("", parsed.action)
        assertEquals(CardParser.UPLOAD_POLICY, parsed.policy)
        // 宛先サイトはキーの後半に入り、前半は policy（ホストが無いため）になる。
        assertEquals("connector.browser.page.upload@github.com|", parsed.key)
    }

    @Test
    fun keeps_an_action_title_when_no_host_is_found() {
        val parsed = CardParser.parse("Use the browser tool to click the button", null, "connector.browser.click", null)

        assertEquals("", parsed.host)
        assertEquals(ApprovalKind.ACTION, parsed.kind)
        assertEquals("Use the browser tool to click the button", parsed.action)
        assertEquals("connector.browser.click", parsed.policy)
    }

    @Test
    fun returns_unknown_for_empty_input() {
        val parsed = CardParser.parse(null, null, null, null)

        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
        assertEquals("", parsed.title)
        assertEquals("", parsed.action)
        assertEquals("|", parsed.key)
    }

    @Test
    fun access_wording_without_a_host_is_missing_information() {
        val parsed = CardParser.parse("Allow access to the page", null, null, null)

        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
        assertTrue(parsed.missingInfo)
    }

    @Test
    fun upload_without_a_destination_site_is_missing_information() {
        val parsed = CardParser.parse(
            "Upload report.pdf",
            null,
            CardParser.UPLOAD_POLICY,
            null,
        )

        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
        assertTrue(parsed.missingInfo)
    }

    @Test
    fun contradictory_access_and_upload_policy_is_ambiguous() {
        val parsed = CardParser.parse(
            "Allow access to github.com and upload report.pdf",
            null,
            CardParser.UPLOAD_POLICY,
            "https://github.com/acme/repo",
        )

        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
        assertTrue(parsed.ambiguous)
    }

    @Test
    fun a_policy_without_a_title_is_missing_information() {
        val parsed = CardParser.parse("", null, "connector.browser.click", null)

        assertEquals(ApprovalKind.UNKNOWN, parsed.kind)
        assertTrue(parsed.missingInfo)
    }
}
