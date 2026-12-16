package com.lexi.akis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.app.Activity
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lexi.akis.R
import kotlin.math.max

/*
 * Bara cam tema (rekord'un bileşen sistemi, Mobil TM renkleri).
 * Bara'nın koyu teması (CastPocket tek tema kullanır).
 */

@Immutable
data class LgColors(
    val bgBase: Color,
    val bgRaised: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val brand: Color,
    val brandSoft: Color,
    val brandDeep: Color,
    val brandSolid: Color,
    val onBrand: Color,
    val brandText: Color,
    val onBrandDeep: Color,
    val glow1: Color,
    val glow2: Color,
    val glow3: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
)

/* Bara: "Mobil TM Glass Tema" tasarımındaki renkler (mavi, enerji temalı). */
val DarkTokens = LgColors(
    bgBase = Color(0xFF07111F),
    bgRaised = Color(0xFF0D1A2E),
    glassFill = Color.White.copy(alpha = 0.07f),
    glassFillStrong = Color.White.copy(alpha = 0.10f),
    glassBorder = Color.White.copy(alpha = 0.14f),
    glassHighlight = Color.White.copy(alpha = 0.22f),
    ink = Color(0xFFEAF1FF),
    inkMuted = Color(0xFFA3B3CE),
    inkFaint = Color(0xFF8395B4),
    brand = Color(0xFF5B8EFF),
    brandSoft = Color(0xFF8FB2FF),
    brandDeep = Color(0xFF14306A),
    brandSolid = Color(0xFF5B8EFF),
    onBrand = Color(0xFF041026),
    brandText = Color(0xFF8FB2FF),
    onBrandDeep = Color(0xFFCFE0FF),
    glow1 = Color(0x661E5BFF),
    glow2 = Color(0x4D00A3E0),
    glow3 = Color(0x381E5BFF),
    success = Color(0xFF2BD49A),
    warning = Color(0xFFFFB020),
    danger = Color(0xFFFF6B6F),
)

val LocalLg = staticCompositionLocalOf { DarkTokens }

/** İkon vurgu rengi (tek tema: renk olduğu gibi). */
fun LgColors.accent(col: Color): Color = col


/** Kısa erişim: Lg.c.brand gibi. */
object Lg {
    val c: LgColors @Composable get() = LocalLg.current

    // Köşeler (radius-*)
    val radiusSm = 10.dp
    val radiusMd = 16.dp
    val radiusLg = 22.dp
    val radiusXl = 30.dp

    // Boşluklar (space-*)
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space5 = 20.dp
    val space6 = 24.dp

    // Süreler (dur-*), ms
    const val durFast = 140
    const val durBase = 240
    const val durSlow = 420
}

// --- Yazı (kalın yok; en fazla 500) ---

private val Inter = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium))
private val JetBrainsMono = FontFamily(Font(R.font.jetbrainsmono_regular, FontWeight.Normal))

object LgType {
    val hero = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.02).em)
    val title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.01).em)
    val heading = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val bodySm = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.08.em)
    val version = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    // CastPocket'te tek tema var: Bara'nın koyu teması
    val c = DarkTokens

    // Durum ve gezinme çubuğu simgeleri: koyu zeminde açık
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    val base = darkColorScheme()
    val scheme = base.copy(
        primary = c.brandSolid, onPrimary = c.onBrand,
        background = c.bgBase, onBackground = c.ink,
        surface = c.bgBase, onSurface = c.ink,
        surfaceVariant = c.glassFillStrong, onSurfaceVariant = c.inkMuted,
        outline = c.glassBorder, error = c.danger,
    )
    CompositionLocalProvider(LocalLg provides c) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography.copy(bodyLarge = LgType.body), content = content)
    }
}

// --- Yüzeyler ---

/** .lg-backdrop: bg-base üzerine üç ışık lekesi. Glass ancak bunun üstünde görünür. */
@Composable
fun Backdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Lg.c
    Box(
        modifier
            .fillMaxSize()
            .background(c.bgBase)
            .drawBehind {
                fun glow(color: Color, x: Float, y: Float, r: Float) = drawRect(
                    Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(size.width * x, size.height * y), radius = r)
                )
                val m = max(size.width, size.height)
                glow(c.glow1, 0.15f, 0.10f, m * 0.55f)
                glow(c.glow2, 0.90f, 0.30f, m * 0.45f)
                glow(c.glow3, 0.40f, 1.00f, m * 0.50f)
            },
        content = content,
    )
}

/**
 * .lg-glass: yarı saydam dolgu, 1px kenar ve üst kenarda ışık çizgisi.
 * Not: gerçek arka plan bulanıklığı (backdrop-filter) Compose'da hazır yok; zemin zaten yumuşak
 * ışık lekelerinden oluştuğu için görünüm saydam dolguyla elde ediliyor.
 */
fun Modifier.glass(c: LgColors, shape: Shape, strong: Boolean = false): Modifier = this
    .clip(shape)
    .background(if (strong) c.glassFillStrong else c.glassFill)
    .drawBehind {
        // üst kenar ışığı (inset highlight)
        val inset = minOf(20.dp.toPx(), size.width / 4f)
        drawLine(c.glassHighlight, Offset(inset, 0.5f), Offset(size.width - inset, 0.5f), strokeWidth = 1.5f)
    }
    .border(1.dp, c.glassBorder, shape)

/** Glass kart (GlassPanel). İç boşluk space-4. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    radius: Dp = Lg.radiusLg,
    strong: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glass(Lg.c, RoundedCornerShape(radius), strong).padding(Lg.space4),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** Bölüm üst etiketi: büyük harf, caption stili. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(java.util.Locale("tr")), style = LgType.caption, color = Lg.c.inkMuted, modifier = modifier)
}

/** Glass ayraç (panel içinde iç ayrım). */
@Composable
fun GlassDivider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(Lg.c.glassBorder).padding(top = 1.dp))
}
