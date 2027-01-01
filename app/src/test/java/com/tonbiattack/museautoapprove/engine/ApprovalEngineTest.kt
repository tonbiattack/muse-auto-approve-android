package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalMode
import com.tonbiattack.museautoapprove.data.LogResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalEngineTest {

    private val all = AppSettings(enabled = true, mode = ApprovalMode.ALL)

    private fun card(
        text: String,
        token: Int = 1,
        approvalId: String = "",
        preview: Boolean = false,
        heading: String = "",
        surface: String = "",
    ) = ApprovalCard(
        token = token,
        text = text,
        heading = heading,
        approvalId = approvalId,
        preview = preview,
        surface = surface,
    )

    @Test
    fun approves_an_allowed_card_once() {
        val outcome = ApprovalEngine().evaluate(listOf(card("Open example.com?")), all, now = 100_000L)

        assertEquals(1, outcome.clicks.size)
        assertEquals(1, outcome.clicks[0].token)
        assertTrue(outcome.clicks[0].preferAlways)
        assertEquals(LogResult.ALLOWED, outcome.logs.single().result)
        assertEquals("example.com", outcome.logs.single().host)
    }

    @Test
    fun disabled_settings_list_waiting_approvals_without_clicking() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Open example.com?")),
            all.copy(enabled = false),
            now = 100_000L,
        )

        assertTrue(outcome.clicks.isEmpty())
        assertEquals(PolicyReason.DISABLED, outcome.pending.single().reason)
        assertEquals(LogResult.WAITING, outcome.logs.single().result)
    }

    @Test
    fun preview_cards_are_expanded_instead_of_clicked() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Open example.com?", token = 7, preview = true)),
            all,
            now = 100_000L,
        )

        assertEquals(7, outcome.expandToken)
        assertTrue(outcome.clicks.isEmpty())
        assertTrue(outcome.pending.isEmpty())
    }

    @Test
    fun background_preview_cards_are_expanded_before_policy_check() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Muse 承認が必要です 確認", token = 7, preview = true, surface = "background")),
            all,
            now = 100_000L,
        )

        assertEquals(7, outcome.expandToken)
        assertTrue(outcome.clicks.isEmpty())
        assertTrue(outcome.pending.isEmpty())
    }

    @Test
    fun background_preview_cards_are_ignored_when_opening_is_disabled() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Muse 承認が必要です 確認", token = 7, preview = true, surface = "background")),
            all.copy(openBackground = false),
            now = 100_000L,
        )

        assertNull(outcome.expandToken)
        assertTrue(outcome.clicks.isEmpty())
    }

    @Test
    fun dry_run_records_the_plan_without_clicking_or_marking_it_handled() {
        val engine = ApprovalEngine()
        val dry = all.copy(dryRun = true)

        val planned = engine.evaluate(listOf(card("Open example.com?", approvalId = "abc")), dry, now = 100_000L)

        assertTrue(planned.clicks.isEmpty())
        assertEquals(1, planned.logs.size)
        assertEquals(LogResult.PLANNED, planned.logs.single().result)
        assertTrue(planned.pending.isEmpty())

        // 同じカードをもう一度評価しても、記録は増えない。
        val again = engine.evaluate(listOf(card("Open example.com?", approvalId = "abc")), dry, now = 200_000L)
        assertTrue(again.logs.isEmpty())
        assertTrue(again.clicks.isEmpty())

        // ドライランを切れば、処理済みになっていないので普通に承認できる。
        val real = engine.evaluate(listOf(card("Open example.com?", approvalId = "abc")), all, now = 300_000L)
        assertEquals(1, real.clicks.size)
        assertEquals(LogResult.ALLOWED, real.logs.single().result)
    }

    @Test
    fun preview_cards_are_ignored_when_opening_is_disabled() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Open example.com?", token = 7, preview = true)),
            all.copy(openBackground = false),
            now = 100_000L,
        )

        assertNull(outcome.expandToken)
        assertTrue(outcome.clicks.isEmpty())
    }

    @Test
    fun manual_cards_wait_and_can_be_approved_once_by_the_app() {
        val engine = ApprovalEngine()
        val settings = AppSettings(enabled = true)
        val first = engine.evaluate(listOf(card("Open example.com?")), settings, now = 10_000L)

        assertEquals(1, first.pending.size)
        assertEquals(PolicyReason.UNTRUSTED, first.pending[0].reason)
        assertEquals(LogResult.WAITING, first.logs.single().result)

        engine.allowOnce(first.pending[0].key)
        val second = engine.evaluate(listOf(card("Open example.com?")), settings, now = 10_700L)

        assertEquals(1, second.clicks.size)
        assertEquals(false, second.clicks[0].preferAlways)
        assertEquals("once", second.logs.single().selected)
        assertEquals(LogResult.ALLOWED, second.logs.single().result)
    }

    @Test
    fun does_not_click_the_same_card_twice_within_the_retry_window() {
        val engine = ApprovalEngine()
        val card = card("Open example.com?", approvalId = "approval-1")

        assertEquals(1, engine.evaluate(listOf(card), all, now = 20_000L).clicks.size)

        val second = engine.evaluate(listOf(card), all, now = 20_500L)
        assertTrue(second.clicks.isEmpty())
        assertTrue(second.pending.isEmpty())
    }

    @Test
    fun reports_handled_when_a_waiting_card_disappears() {
        val engine = ApprovalEngine()
        val settings = AppSettings(enabled = true)

        engine.evaluate(listOf(card("Open example.com?")), settings, now = 10_000L)
        val outcome = engine.evaluate(emptyList(), settings, now = 11_000L)

        assertTrue(outcome.pending.isEmpty())
        assertEquals(LogResult.HANDLED, outcome.logs.single().result)
    }

    @Test
    fun clicks_only_one_card_per_scan_and_rate_limits_the_rest() {
        val outcome = ApprovalEngine().evaluate(
            listOf(card("Open example.com?", token = 1), card("Open github.com?", token = 2)),
            all,
            now = 10_000L,
        )

        assertEquals(1, outcome.clicks.size)
        assertEquals(1, outcome.clicks[0].token)
        assertEquals(1, outcome.pending.size)
        assertEquals(PolicyReason.RATE_LIMITED, outcome.pending[0].reason)
        assertTrue(outcome.pending[0].key.startsWith("github.com|"))
    }

    @Test
    fun gives_up_after_three_clicks_on_the_same_approval() {
        val engine = ApprovalEngine()
        val card = card("Open example.com?")

        engine.evaluate(listOf(card), all, now = 10_000L)
        engine.evaluate(listOf(card), all, now = 16_000L)
        engine.evaluate(listOf(card), all, now = 22_000L)

        val last = engine.evaluate(listOf(card), all, now = 28_000L)
        assertTrue(last.clicks.isEmpty())
        assertEquals(PolicyReason.RETRY_EXHAUSTED, last.pending.single().reason)
        assertTrue(last.logs.any { it.result == LogResult.BLOCKED })
    }

    @Test
    fun disabled_settings_keep_the_approval_waiting() {
        val engine = ApprovalEngine()
        val settings = AppSettings(enabled = true)

        engine.evaluate(listOf(card("Open example.com?")), settings, now = 10_000L)
        val outcome = engine.evaluate(listOf(card("Open example.com?")), settings.copy(enabled = false), now = 11_000L)

        assertTrue(outcome.clicks.isEmpty())
        assertEquals(PolicyReason.DISABLED, outcome.pending.single().reason)
    }

    @Test
    fun allow_once_still_clicks_while_auto_approve_is_off() {
        val engine = ApprovalEngine()
        val settings = AppSettings(enabled = false)
        val waiting = engine.evaluate(listOf(card("Open example.com?")), settings, now = 10_000L)

        engine.allowOnce(waiting.pending.single().key)
        val outcome = engine.evaluate(listOf(card("Open example.com?")), settings, now = 11_000L)

        assertEquals(1, outcome.clicks.size)
        assertTrue(!outcome.clicks.single().preferAlways)
        assertEquals(LogResult.ALLOWED, outcome.logs.single().result)
        assertTrue(outcome.pending.isEmpty())
    }

    @Test
    fun identical_approval_ids_are_not_clicked_twice() {
        val engine = ApprovalEngine()

        assertEquals(1, engine.evaluate(listOf(card("Open example.com?", approvalId = "abc")), all, now = 1_000L).clicks.size)

        val second = engine.evaluate(listOf(card("Open example.com?", token = 2, approvalId = "abc")), all, now = 3_000L)
        assertTrue(second.clicks.isEmpty())
        assertTrue(second.pending.isEmpty())
    }

    @Test
    fun approvals_restored_after_a_restart_are_not_clicked_again() {
        val engine = ApprovalEngine(initialHandled = mapOf("abc" to 1_000L, "example.com|" to 1_000L))

        val outcome = engine.evaluate(
            listOf(card("Open example.com?", approvalId = "abc")),
            all,
            now = 10_000L,
        )

        assertTrue(outcome.clicks.isEmpty())
        assertTrue(outcome.pending.isEmpty())
    }

    @Test
    fun reset_keeps_the_handled_memory_within_the_retry_window() {
        val engine = ApprovalEngine()
        engine.evaluate(listOf(card("Open example.com?", approvalId = "abc")), all, now = 1_000L)
        engine.reset()

        val outcome = engine.evaluate(
            listOf(card("Open example.com?", approvalId = "abc")),
            all,
            now = 4_000L,
        )

        assertTrue(outcome.clicks.isEmpty())
    }
}
