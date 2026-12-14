package com.tonbiattack.museautoapprove.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 公式Museアプリの承認カード検出の回帰テスト。
 *
 * ここで許可系と拒否系が揃ったときだけ検出する。実際のクリックは行わないが、
 * 誤検知で通知が増えすぎないよう、認証画面と片側だけのカードは除外する。
 */
class OfficialApprovalDetectorTest {

    private fun detect(vararg nodes: OfficialNode, pkg: String = OfficialApprovalDetector.OFFICIAL_PACKAGE) =
        OfficialApprovalDetector.detect(pkg, nodes.toList())

    @Test
    fun japanese_approval_card_is_detected() {
        val result = detect(
            OfficialNode("Muse がこの操作の承認を求めています"),
            OfficialNode("一度だけ許可", clickable = true),
            OfficialNode("常に許可", clickable = true),
            OfficialNode("許可しない", clickable = true),
        )
        assertTrue(result.detected)
        assertTrue(result.allowOnce)
        assertTrue(result.allowAlways)
        assertTrue(result.deny)
    }

    @Test
    fun english_approval_card_is_detected() {
        val result = detect(
            OfficialNode("Muse needs approval to open this site"),
            OfficialNode("Allow once", clickable = true),
            OfficialNode("Allow always", clickable = true),
            OfficialNode("Don't allow", clickable = true),
        )
        assertTrue(result.detected)
    }

    @Test
    fun generic_allow_needs_approval_context() {
        assertTrue(
            detect(
                OfficialNode("Approval required"),
                OfficialNode("Allow", clickable = true),
                OfficialNode("Deny", clickable = true),
            ).detected,
        )
        assertFalse(
            detect(
                OfficialNode("Some settings"),
                OfficialNode("Allow", clickable = true),
                OfficialNode("Deny", clickable = true),
            ).detected,
        )
    }

    @Test
    fun other_packages_are_ignored() {
        val result = detect(
            OfficialNode("一度だけ許可", clickable = true),
            OfficialNode("常に許可", clickable = true),
            OfficialNode("許可しない", clickable = true),
            pkg = "com.example.other",
        )
        assertFalse(result.detected)
    }

    @Test
    fun password_screen_is_ignored() {
        val result = detect(
            OfficialNode("ログイン"),
            OfficialNode("", editable = true, password = true),
            OfficialNode("許可する", clickable = true),
            OfficialNode("許可しない", clickable = true),
        )
        assertFalse(result.detected)
    }

    @Test
    fun one_sided_card_is_not_detected() {
        val result = detect(
            OfficialNode("Muse needs approval"),
            OfficialNode("Allow once", clickable = true),
            OfficialNode("Allow always", clickable = true),
        )
        assertFalse(result.detected)
    }

    @Test
    fun deny_label_is_not_treated_as_allow() {
        val result = detect(
            OfficialNode("Approval required"),
            OfficialNode("Don't allow", clickable = true),
        )
        assertFalse(result.allow)
        assertFalse(result.detected)
    }

    @Test
    fun short_japanese_allow_label_is_detected() {
        val result = detect(
            OfficialNode("承認が必要です"),
            OfficialNode("許可", clickable = true),
            OfficialNode("許可しない", clickable = true),
        )
        assertTrue(result.allow)
        assertTrue(result.detected)
    }

    @Test
    fun non_clickable_labels_are_not_buttons() {
        val result = detect(
            OfficialNode("Muse needs approval"),
            OfficialNode("Allow once"),
            OfficialNode("Allow always"),
            OfficialNode("Don't allow"),
        )
        assertFalse(result.detected)
    }
}
