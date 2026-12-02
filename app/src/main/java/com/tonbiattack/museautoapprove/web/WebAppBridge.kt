package com.tonbiattack.museautoapprove.web

import android.webkit.JavascriptInterface

/**
 * ページ内のスクリプトから呼ばれる窓口。公開するのは4つだけ。
 *
 * ページ側は信頼済みの Muse オリジンでしか動かない前提だが、念のため呼び出しのたびに
 * [isTrustedPage] を確認する。壊れた/巨大な JSON はここで捨てる。
 *
 * 注: コールバックのプロパティ名をメソッド名（onCards など）と揃えると、
 * メソッド内の呼び出しが自分自身に解決されて StackOverflowError になる。
 */
class WebAppBridge(
    private val isTrustedPage: () -> Boolean,
    private val cardsSink: (String) -> Unit,
    private val chatsSink: (String) -> Unit,
    private val clickResultSink: (clickId: String, kind: String) -> Unit,
    private val tasksSink: (String) -> Unit = {},
) {

    @JavascriptInterface
    fun onCards(payload: String) {
        if (!isTrustedPage() || payload.length > MAX_CARDS_PAYLOAD) return
        cardsSink(payload)
    }

    @JavascriptInterface
    fun onChats(payload: String) {
        if (!isTrustedPage() || payload.length > MAX_CHATS_PAYLOAD) return
        chatsSink(payload)
    }

    @JavascriptInterface
    fun onClickResult(clickId: String, kind: String) {
        if (!isTrustedPage() || clickId.length > MAX_ID || kind.length > MAX_ID) return
        clickResultSink(clickId, kind)
    }

    @JavascriptInterface
    fun onTasks(payload: String) {
        if (!isTrustedPage() || payload.length > MAX_TASKS_PAYLOAD) return
        tasksSink(payload)
    }

    private companion object {
        const val MAX_CARDS_PAYLOAD = 200_000
        const val MAX_CHATS_PAYLOAD = 20_000
        const val MAX_TASKS_PAYLOAD = 20_000
        const val MAX_ID = 200
    }
}
