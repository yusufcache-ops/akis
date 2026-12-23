package com.lexi.akis.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lexi.akis.stream.RingSide
import com.lexi.akis.stream.Scene
import kotlin.math.abs

private val RingLive = Color(0xFFFF4D61)
private val RingMuted = Color(0xFFFFB020)
private val RingConnecting = Color(0xFF6FA4FF)
private val Panel = Color(0xFF0A0F1C)

/** Kameranın çevresindeki ışık: canlıyken kırmızı, mikrofon kapalıyken sarı, bağlanırken yanıp sönen mavi. */
@Composable
fun CameraRing(live: Boolean, micOn: Boolean, holeRadius: Dp, onClick: () -> Unit) {
    val color = if (!live) RingConnecting else if (micOn) RingLive else RingMuted
    val alpha = if (live) 1f else {
        val a by rememberInfiniteTransition(label = "halka").animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "halka")
        a
    }
    val state = if (!live) "bağlanıyor" else if (micOn) "canlı" else "canlı, mikrofon kapalı"
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { contentDescription = "Hızlı kontrol, $state" }
            .drawBehind {
                val w = 3.dp.toPx(); val r = holeRadius.toPx() + 0.5.dp.toPx() + w / 2; val glow = r + 7.dp.toPx()
                drawCircle(Brush.radialGradient((r - w) / glow to Color.Transparent, r / glow to color.copy(alpha = 0.55f * alpha), 1f to Color.Transparent, center = center, radius = glow), glow)
                drawCircle(color.copy(alpha = alpha), r, style = Stroke(w))
            },
    )
}

/**
 * Kameradan açılan siyah panel. Ölçüler dp'dir ve panelin sol üst köşesine göredir:
 * [holeX], [holeY] kameranın merkezi, [holeR] yarıçapı. İçerik kameranın üstüne gelmez.
 */
@Composable
fun RingPanel(
    side: RingSide, holeX: Float, holeY: Float, holeR: Float, width: Float,
    time: String?, kbps: Int, micOn: Boolean, scene: Scene,
    onMic: () -> Unit, onScene: (Scene) -> Unit, onStop: () -> Unit,
) {
    val top = side == RingSide.TOP
    // Kamera ortadaysa durum satırı iki yanına yerleşir; köşedeyse altına iner
    val header = if (!top) 14f else if (abs(holeX - width / 2) < 40f) (holeY - 10f).coerceAtLeast(6f) else holeY + holeR + 8f
    val start = if (side == RingSide.LEFT) holeX + holeR + 10f else 14f
    val end = if (side == RingSide.RIGHT) width - holeX + holeR + 10f else 14f
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(Lg.durBase)) }
    Column(
        Modifier.width(width.dp)
            .graphicsLayer {
                val s = 0.72f + 0.28f * grow.value
                scaleX = s; scaleY = s; alpha = grow.value
                transformOrigin = TransformOrigin((holeX / width).coerceIn(0f, 1f), if (top) 0f else 0.5f)
            }
            .clip(RoundedCornerShape(34.dp)).background(Panel).clickable(enabled = false) {}
            .padding(start = start.dp, top = header.dp, end = end.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(20.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (time != null) RingLive else RingConnecting))
            Text(if (time != null) "Canlı" else "Bağlanıyor…", style = LgType.section, color = Color.White, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            Text(time ?: "", style = LgType.numSm.copy(fontSize = LgType.bodySm.fontSize), color = Color.White, maxLines = 1, modifier = Modifier.padding(start = 8.dp).weight(1f))
            if (time != null) Text("$kbps kbps", style = LgType.numSm.copy(fontSize = LgType.bodySm.fontSize), color = Color(0xFFB9C4DA), maxLines = 1)
        }
        Row(Modifier.fillMaxWidth()) {
            val quiet = Color.White.copy(alpha = 0.14f); val brand = Lg.c.brand
            val cell = Modifier.weight(1f)
            RingAction(if (micOn) LgIcons.Mic else LgIcons.MicOff, if (micOn) "Sustur" else "Sesi aç", if (micOn) quiet else RingMuted, cell,
                tint = if (micOn) Color.White else Panel, on = !micOn, onClick = onMic)
            RingAction(LgIcons.Monitor, "Ekran", if (scene == Scene.SCREEN) brand else quiet, cell, on = scene == Scene.SCREEN) { onScene(Scene.SCREEN) }
            RingAction(LgIcons.Cup, "Ara", if (scene == Scene.BRB) brand else quiet, cell, on = scene == Scene.BRB) { onScene(Scene.BRB) }
            RingAction(LgIcons.Flag, "Kapanış", if (scene == Scene.END) brand else quiet, cell, on = scene == Scene.END) { onScene(Scene.END) }
            RingAction(LgIcons.Stop, "Durdur", Lg.c.danger, cell, onClick = onStop)
        }
    }
}

@Composable
internal fun RingAction(icon: ImageVector, label: String, color: Color, modifier: Modifier, tint: Color = Color.White, on: Boolean = false, textColor: Color = Color.White, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).semantics { selected = on }.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Text(label, style = LgType.caption, color = textColor, maxLines = 1)
    }
}
