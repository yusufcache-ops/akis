package com.lexi.akis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lexi.akis.data.CrashLog
import com.lexi.akis.stream.Live
import com.lexi.akis.ui.AppTheme
import com.lexi.akis.ui.Backdrop
import com.lexi.akis.ui.NavBar
import com.lexi.akis.ui.SettingsScreen
import com.lexi.akis.ui.StudioScreen
import com.lexi.akis.ui.UpdatePrompt
import com.lexi.akis.ui.softSwap
import com.lexi.akis.update.Updater

/** Tek ekran, iki sekme: Stüdyo ve Ayarlar. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        setContent {
            AppTheme {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                // Geri: Ayarlar'dan Stüdyo'ya döner; Stüdyo'daysa uygulamadan çıkar
                BackHandler(enabled = tab != 0) { tab = 0 }
                Backdrop {
                    AnimatedContent(tab, transitionSpec = { softSwap() }, label = "sekme") { t ->
                        if (t == 0) StudioScreen(onOpenSettings = { tab = 1 }) else SettingsScreen()
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) { NavBar(tab) { tab = it } }
                    UpdatePrompt()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Live.appVisible = true
        Updater.check()
    }

    override fun onStop() {
        Live.appVisible = false
        super.onStop()
    }
}
