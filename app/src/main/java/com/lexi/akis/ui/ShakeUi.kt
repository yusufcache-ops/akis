package com.lexi.akis.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lexi.akis.data.Settings
import com.lexi.akis.stream.Scene
import com.lexi.akis.stream.ShakeSensor

/** Sallayınca altta açılan panel. Alttaki çizgi kapanmaya kalan süreyi gösterir; [touch] değişince baştan başlar. */
@Composable
fun ShakePanel(
    time: String?, kbps: Int, micOn: Boolean, scene: Scene, touch: Int, openMs: Int,
    onMic: () -> Unit, onScene: (Scene) -> Unit, onStop: () -> Unit,
) {
    val c = Lg.c
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(Lg.durBase)) }
    val left = remember { Animatable(1f) }
    LaunchedEffect(touch) { left.snapTo(1f); left.animateTo(0f, tween(openMs, easing = LinearEasing)) }
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 24.dp.toPx() }
            .clip(shape).background(Color.White.copy(alpha = 0.95f)).padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(20.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (time != null) c.danger else c.warning))
            Text(if (time != null) "Canlı" else "Bağlanıyor…", style = LgType.section, color = if (time != null) c.dangerText else c.warningText, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            Text(time ?: "", style = LgType.numSm.copy(fontSize = LgType.bodySm.fontSize), color = c.ink, maxLines = 1, modifier = Modifier.padding(start = 8.dp).weight(1f))
            if (time != null) Text("$kbps kbps", style = LgType.numSm.copy(fontSize = LgType.bodySm.fontSize), color = c.inkMuted, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth()) {
            val quiet = Color(0xFFE8EEF8); val cell = Modifier.weight(1f)
            RingAction(if (micOn) LgIcons.Mic else LgIcons.MicOff, if (micOn) "Sustur" else "Sesi aç", if (micOn) quiet else Color(0xFFFFB020), cell,
                tint = c.ink, on = !micOn, textColor = c.ink, onClick = onMic)
            listOf(Triple(Scene.SCREEN, LgIcons.Monitor, "Ekran"), Triple(Scene.BRB, LgIcons.Cup, "Ara"), Triple(Scene.END, LgIcons.Flag, "Kapanış")).forEach { (value, icon, name) ->
                val on = scene == value
                RingAction(icon, name, if (on) c.brand else quiet, cell, tint = if (on) Color.White else c.ink, on = on, textColor = c.ink) { onScene(value) }
            }
            RingAction(LgIcons.Stop, "Durdur", c.danger, cell, textColor = c.ink, onClick = onStop)
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(3.dp).clip(CircleShape).background(c.ink.copy(alpha = 0.10f))
            .drawBehind { drawRoundRect(c.brand, size = Size(size.width * left.value, size.height), cornerRadius = CornerRadius(size.height / 2)) })
    }
}

/** Ayarlar'daki sallama hassasiyeti ve denemesi: sayfa açıkken telefonu sallayınca sayar. */
@Composable
internal fun ShakeTry(s: Settings, set: (Settings) -> Unit) {
    val c = Lg.c
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var count by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(s.shakeLevel) {
        val sensor = runCatching { ShakeSensor(ctx, s.shakeLevel) { count++; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }.also { it.start() } }.getOrNull()
        onPauseOrDispose { sensor?.stop() }
    }
    FieldLabel("Sallama gücü")
    ChipRow(listOf(0, 1, 2), s.shakeLevel, { listOf("Hafif", "Normal", "Sert")[it] }) { count = 0; set(s.copy(shakeLevel = it)) }
    Text(if (count == 0) "Şimdi telefonu sallayıp dene" else "Algılandı: $count kez", style = LgType.bodySm,
        color = if (count == 0) c.inkMuted else c.successText, modifier = Modifier.padding(top = Lg.space3))
}
