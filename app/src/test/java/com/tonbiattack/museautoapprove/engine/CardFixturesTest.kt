package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.data.ApprovalKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 承認カードの解析結果の回帰テスト（Issue #15）。
 *
 * 個人情報を含まない範囲で、実際のカードに近い文言をフィクスチャとして持つ。
 * Muse の文言やこちらの解析規則を変えたときに、意図しない検出結果の変化へ気づくため。
 */
class CardFixturesTest {

    @Serializable
    private data class Expect(
        val host: String = "",
        val chat: String = "",
        val kind: String = "",
        val action: String = "",
        val site: String = "",
    )

    @Serializable
    private data class Fixture(
        val name: String,
        val text: String = "",
        val heading: String = "",
        val policy: String = "",
        val site: String = "",
        val expect: Expect,
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun fixtures(): List<Fixture> {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/cards.json")) {
            "fixtures/cards.json not found on the test classpath"
        }
        return stream.use { json.decodeFromString<List<Fixture>>(it.readBytes().decodeToString()) }
    }

    @Test
    fun parsed_cards_match_the_fixtures() {
        for (fixture in fixtures()) {
            val parsed = CardParser.parse(fixture.text, fixture.heading, fixture.policy, fixture.site)
            assertEquals(fixture.name + " host", fixture.expect.host, parsed.host)
            assertEquals(fixture.name + " chat", fixture.expect.chat, parsed.chat)
            assertEquals(fixture.name + " kind", ApprovalKind.valueOf(fixture.expect.kind), parsed.kind)
            assertEquals(fixture.name + " action", fixture.expect.action, parsed.action)
            assertEquals(fixture.name + " site", fixture.expect.site, parsed.site)
        }
    }

    @Test
    fun a_card_without_any_signal_is_never_auto_approved() {
        val empty = CardParser.parse(null, null, null, null)
        assertEquals(ApprovalKind.UNKNOWN, empty.kind)
        assertEquals(
            PolicyDecision.Manual(PolicyReason.UNKNOWN),
            ApprovalPolicy.decide(empty, com.tonbiattack.museautoapprove.data.AppSettings(enabled = true), allowOnce = false),
        )
    }
}
