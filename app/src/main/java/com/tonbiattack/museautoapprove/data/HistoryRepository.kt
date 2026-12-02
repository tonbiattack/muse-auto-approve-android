package com.tonbiattack.museautoapprove.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 承認履歴。新しい順に最大 [MAX_ENTRIES] 件だけ端末内に保存する。
 */
class HistoryRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(ApprovalLog.serializer())
    private val state = MutableStateFlow(load())

    val entries: StateFlow<List<ApprovalLog>> = state.asStateFlow()

    @Synchronized
    fun addAll(entries: List<ApprovalLog>) {
        if (entries.isEmpty()) return
        persist((entries + state.value).take(MAX_ENTRIES))
    }

    @Synchronized
    fun update(id: String, transform: (ApprovalLog) -> ApprovalLog) {
        if (state.value.none { it.id == id }) return
        persist(state.value.map { if (it.id == id) transform(it) else it })
    }

    @Synchronized
    fun clear() {
        persist(emptyList())
    }

    private fun persist(next: List<ApprovalLog>) {
        prefs.edit().putString(KEY, json.encodeToString(serializer, next)).apply()
        state.value = next
    }

    private fun load(): List<ApprovalLog> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
    }

    companion object {
        const val PREFS = "muse_history"
        const val KEY = "history_json"
        const val MAX_ENTRIES = 200
    }
}
