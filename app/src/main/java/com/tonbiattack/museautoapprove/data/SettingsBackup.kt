package com.tonbiattack.museautoapprove.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 設定のエクスポート / インポート用のファイル形式。
 *
 * 端末を替えるときに、信頼したサイト・操作・チャットを手で入れ直さずに済ませるためのもの。
 * 中身は設定だけ（履歴・Cookie・ページ本文は含めない）。取り込む側は必ず [AppSettings.normalized]
 * を通すので、上限や壊れた値はここで丸められる。
 */
@Serializable
data class SettingsBackupFile(
    val format: String = SettingsBackup.FORMAT,
    val version: Int = SettingsBackup.VERSION,
    val exportedAt: Long = 0L,
    val settings: AppSettings = AppSettings(),
)

object SettingsBackup {

    const val FORMAT = "muse-auto-approve.settings"

    /** 読み込みを受け付ける最大バージョン。 */
    const val VERSION = 1

    /** これを超えるファイルは読まない（壊れた・巨大なファイルで固まらないように）。 */
    const val MAX_BYTES = 1_000_000

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encode(settings: AppSettings, now: Long = System.currentTimeMillis()): String {
        val file = SettingsBackupFile(exportedAt = now, settings = settings.normalized())
        return json.encodeToString(SettingsBackupFile.serializer(), file)
    }

    /** 壊れたファイル・別形式・新しすぎる形式は null。 */
    fun decode(text: String): AppSettings? {
        if (text.length > MAX_BYTES) return null
        val file = runCatching { json.decodeFromString(SettingsBackupFile.serializer(), text) }
            .getOrNull() ?: return null
        if (file.format != FORMAT) return null
        if (file.version > VERSION) return null
        return file.settings.normalized()
    }
}
