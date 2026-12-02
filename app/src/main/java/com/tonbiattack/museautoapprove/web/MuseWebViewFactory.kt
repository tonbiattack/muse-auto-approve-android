package com.tonbiattack.museautoapprove.web

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.tonbiattack.museautoapprove.BuildConfig

/**
 * Muse の画面を表示するための WebView を作る。機能は必要最小限だけ有効にする。
 *
 * - ファイル/コンテンツ URL へのアクセス、混在コンテンツ、複数ウィンドウ、位置情報は無効
 * - Cookie はファーストパーティのみ（ログインセッションの維持に必要）
 */
object MuseWebViewFactory {

    fun create(context: Context): WebView {
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        val webView = WebView(context)
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            safeBrowsingEnabled = true
            setGeolocationEnabled(false)
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }
        return webView
    }
}
