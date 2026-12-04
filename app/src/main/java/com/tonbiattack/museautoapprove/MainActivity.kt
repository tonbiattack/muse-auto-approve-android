package com.tonbiattack.museautoapprove

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.tonbiattack.museautoapprove.i18n.LocaleHelper
import com.tonbiattack.museautoapprove.notify.PendingNotifier
import com.tonbiattack.museautoapprove.ui.MuseApp
import com.tonbiattack.museautoapprove.ui.MuseTheme

class MainActivity : ComponentActivity() {

    private lateinit var controller: MuseController

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> controller.setScreenOn(false)
                Intent.ACTION_SCREEN_ON -> controller.setScreenOn(true)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        controller = MuseController(this)
        controller.onLanguageChanged = { recreate() }

        // 消灯すると WebView の走査が止まる。止まったことを画面に出すため、点灯状態を追う。
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        setContent {
            MuseTheme {
                MuseApp(controller = controller, onExit = { finish() })
            }
        }

        openFromNotification(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFromNotification(intent)
    }

    /** 通知に添えられたチャット URL を開く。信頼済みオリジン以外は無視する。 */
    private fun openFromNotification(intent: Intent?) {
        val url = intent?.getStringExtra(PendingNotifier.EXTRA_OPEN_URL) ?: return
        intent.removeExtra(PendingNotifier.EXTRA_OPEN_URL)
        controller.openPendingChat(url)
    }

    override fun onResume() {
        super.onResume()
        controller.setForeground(true)
    }

    override fun onPause() {
        controller.setForeground(false)
        super.onPause()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        controller.shutdown()
        super.onDestroy()
    }
}
