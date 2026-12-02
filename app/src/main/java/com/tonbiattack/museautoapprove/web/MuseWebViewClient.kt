package com.tonbiattack.museautoapprove.web

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * アプリ内で開くのは Muse のオリジンだけ。外部リンクは [onBlockedNavigation] で
 * 外部ブラウザへ逃がし、SSL エラーや読み込み失敗は画面に出す。
 */
class MuseWebViewClient(
    private val onBlockedNavigation: (String) -> Unit,
    private val onTrustedPageStarted: (String) -> Unit,
    private val onTrustedPageFinished: () -> Unit,
    private val onPageError: () -> Unit,
    private val onRenderProcessGone: () -> Unit,
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url?.toString().orEmpty()
        if (MuseUrlPolicy.isTrusted(url)) return false
        onBlockedNavigation(url)
        return true
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        if (!MuseUrlPolicy.isTrusted(url)) {
            view.stopLoading()
            if (!url.isNullOrBlank()) onBlockedNavigation(url)
            return
        }
        onTrustedPageStarted(url.orEmpty())
    }

    override fun onPageFinished(view: WebView, url: String?) {
        if (MuseUrlPolicy.isTrusted(url)) onTrustedPageFinished()
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame) onPageError()
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel()
        onPageError()
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        onRenderProcessGone()
        return true
    }
}
