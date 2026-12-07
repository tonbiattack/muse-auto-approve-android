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

    /**
     * クイック設定タイルや設定のインポートなど、このインスタンス以外からの書き込みにも
     * 追従する。同じキーの変更だけを拾い、値が変わったときだけ状態を差し替える。
     */
    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != KEY) return@OnSharedPreferenceChangeListener
        val loaded = load()
        if (loaded != state.value) state.value = loaded
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    @Synchronized
    fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val next = transform(state.value).normalized()
        prefs.edit().putString(KEY, json.encodeToString(AppSettings.serializer(), next)).apply()
        state.value = next
        return next
    }

    @Synchronized
    fun reset(): AppSettings = update { AppSettings() }

    /** 設定を丸ごと差し替える（バックアップからの復元）。 */
    @Synchronized
    fun replaceAll(settings: AppSettings): AppSettings {
        val next = settings.normalized()
        prefs.edit().putString(KEY, json.encodeToString(AppSettings.serializer(), next)).apply()
        state.value = next
        return next
    }

    fun exportJson(): String = SettingsBackup.encode(state.value)

    /** 読めない・形式が違うときは null（設定は変えない）。 */
    fun importJson(text: String): AppSettings? {
        val decoded = SettingsBackup.decode(text) ?: return null
        return replaceAll(decoded)
    }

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
