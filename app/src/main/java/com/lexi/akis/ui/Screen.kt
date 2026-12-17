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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Sayfa iskeleti: kaydırılan içerik. Başlık üstteki sabit [TitleTabs]'tedir; zemin arkadaki Backdrop'tan gelir. */
@Composable
fun Page(subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Lg.c
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .navigationBarsPadding().padding(horizontal = Lg.space4).padding(top = 12.dp, bottom = 40.dp),
    ) {
        if (subtitle != null) Text(subtitle, style = LgType.section, color = c.inkMuted, modifier = Modifier.padding(start = Lg.space3))
        content()
    }
}

/**
 * Üstteki başlık sekmeleri: sayfa adları yan yana büyük başlık olarak durur.
 * [position] kaydırmayla birlikte değişen sayfa konumudur (0 = ilk sayfa, 0.5 = iki sayfanın ortası);
 * bulunulan sayfa koyu ve altı çizgili, diğeri soluk görünür.
 */
@Composable
fun TitleTabs(titles: List<String>, position: Float, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Lg.c
    Row(modifier.padding(horizontal = Lg.space4 + Lg.space3), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        titles.forEachIndexed { i, title ->
            val on = (1f - kotlin.math.abs(position - i)).coerceIn(0f, 1f)
            Column(
                Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .semantics { selected = on > 0.5f; role = Role.Tab },
            ) {
                Text(title, style = LgType.hero, color = lerp(Color(0xFF7A869F), c.ink, on), maxLines = 1)
                Box(Modifier.padding(top = 6.dp).size(width = 28.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.brand.copy(alpha = on)))
            }
        }
    }
}

/** Küçük renkli durum noktası. */
@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(999.dp)).background(color))
}
