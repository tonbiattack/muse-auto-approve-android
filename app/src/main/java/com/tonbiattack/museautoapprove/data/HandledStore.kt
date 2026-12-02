package com.tonbiattack.museautoapprove.data

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * 直前に処理した承認の記録。プロセスが再生成されても「同じ承認を二度押さない」ために
 * SharedPreferences に残す。一定時間（[TTL_MS]）だけ有効で、件数も上限を設ける。
 */
class HandledStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** 保存済みの記録を読み、古いものを落として返す。 */
    fun load(now: Long = System.currentTimeMillis()): Map<String, Long> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
        val decoded = runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrNull()
        val pruned = prune(decoded.orEmpty(), now)
        if (pruned.size != decoded?.size) save(pruned)
        return pruned
    }

    fun save(entries: Map<String, Long>) {
        runCatching {
            prefs.edit().putString(KEY, json.encodeToString(prune(entries, System.currentTimeMillis()))).apply()
        }
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        const val PREFS = "muse_handled"
        const val KEY = "handled_json"
        const val TTL_MS = 10 * 60_000L
        const val MAX_ENTRIES = 100

        /**
         * 期限切れ（TTL 超過・未来の時刻）を落とし、新しい順に [max] 件だけ残す。
         * SharedPreferences に触らないので単体テストできる。
         */
        fun prune(
            entries: Map<String, Long>,
            now: Long,
            ttl: Long = TTL_MS,
            max: Int = MAX_ENTRIES,
        ): Map<String, Long> = entries
            .filterValues { at -> at <= now && now - at < ttl }
            .entries
            .sortedByDescending { it.value }
            .take(max)
            .associate { it.key to it.value }
    }
}
