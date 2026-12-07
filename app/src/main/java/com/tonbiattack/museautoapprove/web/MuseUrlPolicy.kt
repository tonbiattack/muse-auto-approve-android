package com.tonbiattack.museautoapprove.web

import java.net.URI

/**
 * アプリ内で開いてよい URL を決める。Muse の本番オリジンだけを「信頼」し、
 * 承認スクリプトはそのオリジンでしか動かさない。ログイン中継に使われる
 * Meta / Apple / Google の認証ドメインは、ログインを完了させるためだけに
 * WebView 内での表示を許可する（信頼扱いにはしない）。
 * `javascript:` や `intent:` は決して許可しない。
 */
object MuseUrlPolicy {

    const val HOME_URL = "https://muse.ai/"

    private val ROOTS = listOf("muse.ai")

    /**
     * ログインのリダイレクト中継に現れる認証ドメイン。
     * ここに載っていても [isTrusted] は false を返すので、承認カードの走査や
     * ブリッジの実行対象にはならない。
     */
    private val LOGIN_ROOTS = listOf(
        "facebook.com",
        "messenger.com",
        "meta.com",
        "appleid.apple.com",
        "accounts.google.com",
    )

    fun isTrusted(url: String?): Boolean = matches(url, ROOTS)

    /**
     * ログイン中継のドメインかどうか。true でも「信頼済み」ではない。
     * 条件は [isTrusted] と同じ（https・ポート 443・ユーザー情報なし）。
     */
    fun isLoginHost(url: String?): Boolean = matches(url, LOGIN_ROOTS)

    fun isExternalHttp(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)
    }

    private fun matches(url: String?, roots: List<String>): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        val port = uri.port
        if (port != -1 && port != 443) return false
        return roots.any { host == it || host.endsWith(".$it") }
    }
}
