package com.tonbiattack.museautoapprove.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 設定の保存先。SharedPreferences に JSON 1本で置く。書き込みは同期的に状態へ反映し、
 * 読み手（UI / ブリッジ / エンジン）は常に最新の [AppSettings] を見る。
 */
class SettingsRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val state = MutableStateFlow(load())

    val settings: StateFlow<AppSettings> = state.asStateFlow()

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(state.value).normalized()
        prefs.edit().putString(KEY, json.encodeToString(AppSettings.serializer(), next)).apply()
        state.value = next
        return next
    }

    @Synchronized
    fun reset(): AppSettings = update { AppSettings() }

    private fun load(): AppSettings {
        val raw = prefs.getString(KEY, null) ?: return AppSettings()
        return runCatching { json.decodeFromString(AppSettings.serializer(), raw) }
            .getOrDefault(AppSettings())
            .normalized()
    }

    companion object {
        const val PREFS = "muse_settings"
        const val KEY = "settings_json"

        /** 画面の文字列を切り替えるためだけに言語設定を読む。壊れていれば自動判定。 */
        fun readLanguage(context: Context): String {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return "auto"
            return runCatching {
                val root = Json.parseToJsonElement(raw).jsonObject
                root["language"]?.jsonPrimitive?.content ?: "auto"
            }.getOrDefault("auto")
        }
    }
}
