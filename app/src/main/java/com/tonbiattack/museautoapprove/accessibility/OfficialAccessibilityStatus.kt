package com.tonbiattack.museautoapprove.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** 公式Muse連携のAccessibilityServiceが端末設定で有効かどうか。 */
object OfficialAccessibilityStatus {

    fun isEnabled(context: Context): Boolean {
        // 端末のユーザー補助そのものがオフのとき、enabled_accessibility_services に
        // コンポーネント名が残っていてもサービスは動いていない。
        val master = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0,
        )
        if (master != 1) return false

        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val component = ComponentName(context, MuseAccessibilityService::class.java)
        val full = component.flattenToString()
        val short = "${context.packageName}/.accessibility.MuseAccessibilityService"
        return enabled.split(':').any { it.equals(full, ignoreCase = true) || it.equals(short, ignoreCase = true) }
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
