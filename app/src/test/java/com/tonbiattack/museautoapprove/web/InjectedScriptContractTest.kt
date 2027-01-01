package com.tonbiattack.museautoapprove.web

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ページへ注入するスクリプトの契約テスト（Issue #15）。
 *
 * DOM 走査は JS 側に閉じているため、セレクタやブリッジの入口が消えたことに
 * 気づけるよう、最低限の契約だけを固定する。
 */
class InjectedScriptContractTest {

    private val script: String = File("src/main/assets/muse_approval.js").readText()

    @Test
    fun card_selectors_are_present() {
        assertTrue(script.contains("data-testid=\"hatch-inline-approval-card\""))
        assertTrue(script.contains("data-hatch-approval-primary-action=\"true\""))
        assertTrue(script.contains("data-maa-approval-id"))
    }

    @Test
    fun bridge_entry_points_are_present() {
        assertTrue(script.contains("window.MuseApprove.onCards"))
        assertTrue(script.contains("window.MuseApprove.onChats"))
        assertTrue(script.contains("window.MuseApprove.onClickResult"))
        assertTrue(script.contains("__MAA_ANDROID_RUNTIME__"))
    }

    @Test
    fun issue_8_viewport_shim_is_present() {
        assertTrue(script.contains("installViewportFix"))
        assertTrue(script.contains("--maa-vh"))
    }

    @Test
    fun menu_trigger_is_not_treated_as_once() {
        assertTrue(script.contains("var menuTrigger = b.hasAttribute('aria-haspopup')"))
        assertTrue(script.contains("function closeMenu(menu)"))
        assertTrue(script.contains("await new Promise(function (resolve) { setTimeout(resolve, 100); })"))
    }

    @Test
    fun background_approval_banner_is_supported() {
        assertTrue(script.contains("function backgroundReviewButton"))
        assertTrue(script.contains("data-hatch-background-approval-surface"))
        assertTrue(script.contains("BACKGROUND_REVIEW_TEXT"))
    }

    @Test
    fun plain_text_is_not_logged() {
        // カード本文やチャット名を logcat に流さない。
        assertTrue(!script.contains("console.log(payload"))
        assertTrue(!script.contains("console.log(body"))
    }
}
