package com.tonbiattack.museautoapprove

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tonbiattack.museautoapprove.i18n.LocaleHelper
import com.tonbiattack.museautoapprove.ui.MuseApp
import com.tonbiattack.museautoapprove.ui.MuseTheme

class MainActivity : ComponentActivity() {

    private lateinit var controller: MuseController

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        controller = MuseController(this)
        controller.onLanguageChanged = { recreate() }

        setContent {
            MuseTheme {
                MuseApp(controller = controller, onExit = { finish() })
            }
        }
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
        controller.shutdown()
        super.onDestroy()
    }
}
