package com.lexi.akis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.lexi.akis.ui.TitleTabs
import kotlinx.coroutines.launch
import com.lexi.akis.data.CrashLog
import com.lexi.akis.stream.Live
import com.lexi.akis.ui.AppTheme
import com.lexi.akis.ui.Backdrop
import com.lexi.akis.ui.SettingsScreen
import com.lexi.akis.ui.StudioScreen
import com.lexi.akis.ui.UpdatePrompt
import com.lexi.akis.update.Updater

/** Tek ekran, iki sekme: Stüdyo ve Ayarlar. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        setContent { AkisApp() }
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

/** Uygulamanın tamamı: üstte başlık sekmeleri, altında yana kaydırılan iki sayfa (Stüdyo, Ayarlar). */
@Composable
fun AkisApp() {
    AppTheme {
        val pager = rememberPagerState { 2 }
        val scope = rememberCoroutineScope()
        fun go(page: Int) { scope.launch { pager.animateScrollToPage(page) } }
        // Geri: Ayarlar'dan Stüdyo'ya döner; Stüdyo'daysa uygulamadan çıkar
        BackHandler(enabled = pager.currentPage != 0) { go(0) }
        // Ayarlar'da bir grup sayfası açıkken başlık sekmeleri gizlenir ve yana kaydırma kapanır
        var detail by remember { mutableStateOf(false) }
        Backdrop {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                AnimatedVisibility(!detail) {
                    TitleTabs(listOf("Stüdyo", "Ayarlar"), pager.currentPage + pager.currentPageOffsetFraction, ::go, Modifier.padding(top = 28.dp, bottom = 8.dp))
                }
                // İçerik başlığın altından kayarken üst kenarda yumuşakça kaybolur
                HorizontalPager(
                    pager,
                    userScrollEnabled = !detail,
                    modifier = Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, endY = 12.dp.toPx()), blendMode = BlendMode.DstIn)
                    },
                ) { page -> if (page == 0) StudioScreen(onOpenSettings = { go(1) }) else SettingsScreen(onDetail = { detail = it }) }
            }
            UpdatePrompt()
        }
    }
}
