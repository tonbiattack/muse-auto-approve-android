package com.tonbiattack.museautoapprove.core

import java.net.URI

private val INVISIBLE = Regex("[\\u200e\\u200f\\u2066-\\u2069]")
private val WHITESPACE = Regex("\\s+")
private val HOST = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,}", RegexOption.IGNORE_CASE)
private val SCHEME = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)

/**
 * ホスト名の正規化と照合。muse の承認カードやユーザー入力から来る文字列を、
 * 「小文字のホスト名」または空文字に揃える。
 */
object Hosts {

    fun clean(text: String?): String =
        (text ?: "").replace(INVISIBLE, "").replace(WHITESPACE, " ").trim()

    /** URL・ホスト名・`*.example.com` のいずれも受け取り、ホスト名だけを返す。認識できなければ空文字。 */
    fun normalize(input: String?): String {
        var value = clean(input).lowercase().removePrefix("*.")
        if (value.isEmpty()) return ""
        if (SCHEME.containsMatchIn(value)) {
            value = runCatching { URI(value).host.orEmpty() }.getOrDefault("")
        }
        value = value
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .trimEnd('.')
        if (value.isEmpty()) return ""
        return HOST.matchEntire(value)?.value.orEmpty()
    }

    fun bare(host: String): String = host.trim().lowercase().removePrefix("www.")

    /** [ruleHost] が [host] と一致するか。[includeSubdomains] が true なら配下のサブドメインも許可する。 */
    fun matches(ruleHost: String, includeSubdomains: Boolean, host: String): Boolean {
        if (ruleHost.isBlank() || host.isBlank()) return false
        val rule = bare(ruleHost)
        val target = bare(host)
        return target == rule || (includeSubdomains && target.endsWith(".$rule"))
    }
}
