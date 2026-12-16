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
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.draw.shadow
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
    // Akış açık cam teması: metin için koyu tonlar, çizgiler, pasif iz
    val successText: Color,
    val warningText: Color,
    val dangerText: Color,
    val divider: Color,
    val inputBorder: Color,
    val track: Color,
    val window: Color,
)

/* Akış: One UI tarzı açık cam tema (Akış tasarım değerleri). */
val AkisTokens = LgColors(
    bgBase = Color(0xFFF4F6FA),
    bgRaised = Color(0xFFFFFFFF),
    glassFill = Color.White.copy(alpha = 0.62f),         // kart
    glassFillStrong = Color(0xFFE8EEF8).copy(alpha = 0.85f), // giriş, segment, ikincil buton
    glassBorder = Color.White.copy(alpha = 0.75f),
    glassHighlight = Color.White.copy(alpha = 0.95f),
    ink = Color(0xFF0E1A33),
    inkMuted = Color(0xFF4A5878),
    inkFaint = Color(0xFF5F6B85),
    brand = Color(0xFF2F6BF0),
    brandSoft = Color(0xFF6FA4FF),
    brandDeep = Color(0xFF2F6BF0).copy(alpha = 0.12f),  // etkin sekme, ikon kutusu
    brandSolid = Color(0xFF2F6BF0),
    onBrand = Color.White,
    brandText = Color(0xFF2459D9),
    onBrandDeep = Color(0xFF2459D9),
    glow1 = Color(0xFFA9C8FF).copy(alpha = 0.80f),     // açık mavi leke
    glow2 = Color(0xFF9EE7EF).copy(alpha = 0.60f),     // camgöbeği leke
    glow3 = Color(0xFFDCD3FF).copy(alpha = 0.65f),     // lavanta leke
    success = Color(0xFF1FA463),
    warning = Color(0xFFE89A00),
    danger = Color(0xFFD93445),
    successText = Color(0xFF127A48),
    warningText = Color(0xFF8F5300),
    dangerText = Color(0xFFB02536),
    divider = Color(0xFF0E1A33).copy(alpha = 0.07f),
    inputBorder = Color(0xFF0E1A33).copy(alpha = 0.08f),
    track = Color(0xFF0E1A33).copy(alpha = 0.16f),
    window = Color.White.copy(alpha = 0.86f),
)

val LocalLg = staticCompositionLocalOf { AkisTokens }

/** İkon vurgu rengi (tek tema: renk olduğu gibi). */
fun LgColors.accent(col: Color): Color = col


/** Kısa erişim: Lg.c.brand gibi. */
object Lg {
    val c: LgColors @Composable get() = LocalLg.current

    // Köşeler (radius-*)
    val radiusSm = 14.dp   // giriş alanı
    val radiusMd = 16.dp   // ikon kutusu, uyarı kutusu
    val radiusLg = 20.dp   // istatistik kartı
    val radiusCard = 26.dp // kart, ayar grubu
    val radiusXl = 32.dp   // pencere

    // Boşluklar (space-*)
    val space2 = 8.dp
    val space3 = 12.dp
    val space4 = 16.dp
    val space5 = 20.dp
    val space6 = 24.dp

    // Süreler (dur-*), ms
    const val durFast = 100  // dokunma geri bildirimi
    const val durBase = 200  // anahtar, segment, sahne seçimi
    const val durSlow = 320  // pencere açılışı
}

// --- Yazı (kalın yok; en fazla 500) ---

private val Inter = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium))
private val JetBrainsMono = FontFamily(Font(R.font.jetbrainsmono_regular, FontWeight.Normal))

object LgType {
    val hero = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 40.sp, lineHeight = 48.sp)          // büyük başlık
    val title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 32.sp, lineHeight = 40.sp)         // kurulum başlığı
    val window = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp)        // pencere başlığı
    val heading = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)       // kart başlığı
    val button = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp)        // büyük buton
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp)
    val section = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)       // alt başlık / bölüm
    val label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
    val bodySm = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)       // etiket
    val numLg = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp)
    val version = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp) // sayı · normal
    val numSm = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    // Akış'ta tek tema var: açık cam
    val c = AkisTokens

    // Durum ve gezinme çubuğu simgeleri: açık zeminde koyu
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }

    val base = lightColorScheme()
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

/** Zemin: açık gri-beyaz üzerinde büyük, yumuşak renk lekeleri (açık mavi, camgöbeği, lavanta). Cam ancak bunlarla görünür. */
@Composable
fun Backdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Lg.c
    Box(
        modifier
            .fillMaxSize()
            .background(c.bgBase)
            .drawBehind {
                val k = size.width / 412.dp.toPx() // tasarım 412 dp genişlik için
                fun blob(color: Color, cx: Float, cy: Float, d: Float) {
                    val r = d.dp.toPx() * k / 2 * 1.35f // bulanık kenar için biraz geniş
                    val center = Offset(cx.dp.toPx() * k + r / 1.35f, cy.dp.toPx() * k + r / 1.35f)
                    drawCircle(Brush.radialGradient(0f to color, 0.55f to color.copy(alpha = color.alpha * 0.55f), 1f to Color.Transparent, center = center, radius = r), r, center)
                }
                blob(c.glow1, -130f, -110f, 430f)
                blob(c.glow2, 412f - 360f + 150f, 330f, 360f)
                blob(c.glow3, -90f, 700f, 340f)
                blob(Color(0xFFA9C8FF).copy(alpha = 0.55f), 412f - 340f + 140f, 1360f, 340f)
            },
        content = content,
    )
}

/**
 * Buzlu cam: yarı saydam beyaz dolgu, 1 px beyaz kenar, üstte ışık çizgisi, mavi tonlu yumuşak gölge.
 * Not: gerçek arka plan bulanıklığı Compose'da yok; zemin zaten bulanık lekelerden oluştuğu için görünüm dolguyla elde ediliyor.
 * strong = giriş alanı / segment: daha opak, koyu ince kenar.
 */
fun Modifier.glass(c: LgColors, shape: Shape, strong: Boolean = false, elevation: Dp = if (strong) 0.dp else 12.dp): Modifier = this
    .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, ambientColor = Color(0x2E2F6BF0), spotColor = Color(0x2E2F6BF0)) else Modifier)
    .clip(shape)
    .background(if (strong) c.glassFillStrong else c.glassFill)
    .drawBehind {
        if (!strong) {
            val inset = minOf(20.dp.toPx(), size.width / 4f)
            drawLine(c.glassHighlight, Offset(inset, 0.5f), Offset(size.width - inset, 0.5f), strokeWidth = 1.5f)
        }
    }
    .border(1.dp, if (strong) c.inputBorder else c.glassBorder, shape)

/** Glass kart (GlassPanel). İç boşluk space-4. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    radius: Dp = Lg.radiusCard,
    strong: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glass(Lg.c, RoundedCornerShape(radius), strong).padding(Lg.space5),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** Bölüm üst etiketi: büyük harf, caption stili. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, style = LgType.section, color = Lg.c.inkMuted, modifier = modifier)
}

/** Glass ayraç (panel içinde iç ayrım). */
@Composable
fun GlassDivider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(Lg.c.glassBorder).padding(top = 1.dp))
}
