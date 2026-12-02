package com.tonbiattack.museautoapprove.i18n

import android.content.Context
import android.content.res.Configuration
import com.tonbiattack.museautoapprove.data.SettingsRepository
import java.util.Locale

/**
 * Applies the language chosen in the settings before the activity is created.
 *
 * "auto" keeps the system locale. Everything else pins the app locale so that the
 * Compose strings, the WebView UI language and Java date formatting stay consistent.
 */
object LocaleHelper {

    fun wrap(base: Context): Context {
        val language = SettingsRepository.readLanguage(base)
        val locale = when (language) {
            "ja" -> Locale.JAPANESE
            "en" -> Locale.ENGLISH
            else -> return base
        }
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        return base.createConfigurationContext(configuration)
    }
}
