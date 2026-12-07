package com.tonbiattack.museautoapprove.notify

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.tonbiattack.museautoapprove.MainActivity
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.data.SettingsRepository

/**
 * クイック設定タイル。タップで緊急停止と再開を切り替える。
 * 自動承認がオフのときは何も止めるものがないので、アプリを開く。
 */
@RequiresApi(Build.VERSION_CODES.N)
class MuseTileService : TileService() {

    private val repo by lazy { SettingsRepository(this) }

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        val current = repo.settings.value
        if (!current.enabled) {
            openApp()
            return
        }
        repo.update { it.copy(emergencyStopped = !it.emergencyStopped) }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val settings = repo.settings.value
        val active = settings.enabled && !settings.emergencyStopped
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_approve)
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !settings.enabled -> getString(R.string.tile_state_off)
                settings.emergencyStopped -> getString(R.string.tile_state_stopped)
                else -> getString(R.string.tile_state_watching)
            }
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** 設定が変わったらタイルの表示を更新してもらう。 */
        fun requestRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, MuseTileService::class.java),
                )
            }
        }
    }
}
