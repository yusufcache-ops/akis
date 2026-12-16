package com.lexi.akis.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Sayfa iskeleti: üstte başlık, kaydırılan içerik, altta menüye yer. Zemin arkadaki Backdrop'tan gelir. */
@Composable
fun Page(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Lg.c
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Lg.space5).padding(top = Lg.space5, bottom = 128.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (subtitle != null) Text(subtitle, style = LgType.bodySm, color = c.inkMuted)
                Text(title, style = LgType.title, color = c.ink)
            }
            action?.invoke()
        }
        content()
    }
}

/** Alt menü: Bara cam hapı, seçili sekme mavi zeminli. */
@Composable
fun NavBar(selected: Int, onSelect: (Int) -> Unit) {
    val c = Lg.c
    val tabs = listOf(Triple(LgIcons.Cast, "Stüdyo", 0), Triple(LgIcons.Settings, "Ayarlar", 1))
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(Lg.radiusXl)).background(c.bgRaised.copy(alpha = 0.82f))
                .glass(c, RoundedCornerShape(Lg.radiusXl)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (icon, label, i) ->
                val on = i == selected
                val bg by animateColorAsState(if (on) c.brandDeep else Color.Transparent, tween(Lg.durBase), label = "tab")
                val tint by animateColorAsState(if (on) c.onBrandDeep else c.inkMuted, tween(Lg.durBase), label = "tabTint")
                Column(
                    Modifier.weight(1f).padding(horizontal = 4.dp).height(54.dp).clip(RoundedCornerShape(Lg.radiusLg)).background(bg)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(label, style = LgType.caption.copy(letterSpacing = LgType.bodySm.letterSpacing), color = tint, maxLines = 1)
                }
            }
        }
    }
}

/** Küçük renkli durum noktası. */
@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(999.dp)).background(color))
}
