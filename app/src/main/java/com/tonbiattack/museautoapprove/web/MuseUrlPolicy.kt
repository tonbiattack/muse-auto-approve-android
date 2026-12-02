package com.tonbiattack.museautoapprove.web

import java.net.URI

/**
 * アプリ内で開いてよい URL を決める。Muse の本番ドメインだけを許可し、
 * それ以外は外部ブラウザに渡す。`javascript:` や `intent:` は決して許可しない。
 */
object MuseUrlPolicy {

    const val HOME_URL = "https://muse.ai/"

    private val ROOTS = listOf("muse.ai")

    fun isTrusted(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        val port = uri.port
        if (port != -1 && port != 443) return false
        return ROOTS.any { host == it || host.endsWith(".$it") }
    }

    fun isExternalHttp(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)
    }
}
