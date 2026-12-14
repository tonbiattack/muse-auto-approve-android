package com.tonbiattack.museautoapprove.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tonbiattack.museautoapprove.MainActivity
import com.tonbiattack.museautoapprove.R

/**
 * 公式 Muse アプリの承認待ちを知らせる通知。
 *
 * 画面の内容は通知に載せない。タップすると公式アプリを開くだけで、
 * この通知から承認・拒否はできない。
 */
class OfficialNotifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_official_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_official_channel_description)
            },
        )
    }

    // canNotify() で通知の有効性と POST_NOTIFICATIONS を確認済み。
    @SuppressLint("MissingPermission")
    fun notifyPending() {
        if (!canNotify()) return
        val settingsIntent = settingsIntent()
        val officialIntent = officialAppIntent()
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_approve)
            .setContentTitle(context.getString(R.string.notification_official_title))
            .setContentText(context.getString(R.string.notification_official_body))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notification_official_body)),
            )
            .setContentIntent(officialIntent ?: settingsIntent)
            .addAction(0, context.getString(R.string.notification_official_settings), settingsIntent)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        }
    }

    @SuppressLint("MissingPermission")
    fun cancel() {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun officialAppIntent(): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(OFFICIAL_PACKAGE) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            OFFICIAL_REQUEST,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun settingsIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            SETTINGS_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canNotify(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    companion object {
        const val CHANNEL_ID = "official_approvals"
        const val NOTIFICATION_ID = 3001
        const val OFFICIAL_PACKAGE = "com.facebook.aura"
        private const val OFFICIAL_REQUEST = 10
        private const val SETTINGS_REQUEST = 11
    }
}
