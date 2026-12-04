package com.tonbiattack.museautoapprove.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 許可・拒否ボタンの文字判定の回帰テスト（Issue #15）。
 *
 * JS 側はこの正規表現（Kotlin から configure で渡す）だけでクリック対象を選ぶ。
 * 判定を緩めすぎると危険なボタンを押してしまうため、代表的な文言を固定する。
 */
class ButtonPatternsTest {

    private fun isAlways(label: String) = Patterns.ALWAYS.containsMatchIn(label)

    private fun isOnce(label: String) = Patterns.ONCE.containsMatchIn(label)

    private fun isDeny(label: String) = Patterns.DENY.containsMatchIn(label)

    @Test
    fun always_allow_labels() {
        assertTrue(isAlways("常に許可"))
        assertTrue(isAlways("常に許可する"))
        assertTrue(isAlways("Always allow"))
        assertTrue(isAlways("allow always"))
        assertTrue(isAlways("一律允許"))
    }

    @Test
    fun once_labels() {
        assertTrue(isOnce("今回だけ許可"))
        assertTrue(isOnce("今回のみ許可"))
        assertTrue(isOnce("1回だけ許可する"))
        assertTrue(isOnce("許可"))
        assertTrue(isOnce("Allow"))
        assertTrue(isOnce("Allow once"))
    }

    @Test
    fun deny_labels() {
        assertTrue(isDeny("許可しない"))
        assertTrue(isDeny("このサイトを許可しない"))
        assertTrue(isDeny("拒否する"))
        assertTrue(isDeny("Don't allow"))
        assertTrue(isDeny("Decline"))
    }

    @Test
    fun buttons_that_must_not_be_clicked_are_unclassified() {
        // 許可系でも拒否系でもないものは「クリック対象なし」になる。
        assertFalse(isAlways("常に許可しない"))
        assertFalse(isOnce("常に許可しない"))
        assertFalse(isAlways("Allow all"))
        assertFalse(isOnce("Allow all"))
        assertFalse(isAlways("許可しない"))
        assertFalse(isOnce("許可しない"))
        // 拒否ボタンは許可系として扱わない。
        assertFalse(isAlways("Don't allow"))
        assertFalse(isOnce("Don't allow"))
    }
}
