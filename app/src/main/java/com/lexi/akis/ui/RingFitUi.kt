package com.lexi.akis.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lexi.akis.data.Settings
import com.lexi.akis.stream.Ring

/** Kamera halkasının ince ayarı: açıkken halka gerçek yerinde görünür, düğmelerle kameraya oturtulur. */
@Composable
internal fun RingFit(s: Settings, set: (Settings) -> Unit) {
    val c = Lg.c
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(false) }
    var ring by remember { mutableStateOf<Ring?>(null) }
    // Sayfadan ya da uygulamadan çıkınca deneme halkası kalkar
    LifecycleResumeEffect(on) {
        if (on) ring = runCatching { Ring(ctx.applicationContext, preview = true) {}.also { it.show() } }.getOrNull()
        onPauseOrDispose { ring?.hide(); ring = null }
    }
    LaunchedEffect(s.ringX, s.ringY, s.ringSize) { ring?.refit(s) }

    LgButton(if (on) "Tamam" else "Halkayı kameraya oturt", {
        if (on || android.provider.Settings.canDrawOverlays(ctx)) on = !on
        else {
            Toast.makeText(ctx, "Önce \"üstte gösterme\" iznini ver, sonra yeniden dokun.", Toast.LENGTH_LONG).show()
            ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        }
    }, Modifier.fillMaxWidth().padding(top = Lg.space3), kind = if (on) BtnKind.PRIMARY else BtnKind.GLASS)
    if (!on) return
    Text("Telefonu dik tut, üstteki kırmızı halkayı kameranın çevresine getir", style = LgType.bodySm, color = c.inkMuted, modifier = Modifier.padding(top = Lg.space3))
    val max = Settings.RING_MAX
    Stepper("Yukarı / aşağı", s.ringY, "yukarı", "aşağı") { set(s.copy(ringY = it.coerceIn(-max, max))) }
    Stepper("Sola / sağa", s.ringX, "sola", "sağa") { set(s.copy(ringX = it.coerceIn(-max, max))) }
    Stepper("Boyut", s.ringSize, "küçült", "büyüt") { set(s.copy(ringSize = it.coerceIn(-max, max))) }
    if (s.ringX != 0 || s.ringY != 0 || s.ringSize != 0)
        LgButton("Sıfırla", { set(s.copy(ringX = 0, ringY = 0, ringSize = 0)) }, Modifier.fillMaxWidth().padding(top = Lg.space2), kind = BtnKind.GHOST)
}

@Composable
private fun Stepper(label: String, value: Int, less: String, more: String, onChange: (Int) -> Unit) {
    val c = Lg.c
    Row(Modifier.fillMaxWidth().padding(top = Lg.space2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = LgType.label, color = c.ink, modifier = Modifier.weight(1f))
        Step("−", "$label: $less") { onChange(value - 1) }
        Text(if (value > 0) "+$value" else "$value", style = LgType.version, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.width(40.dp))
        Step("+", "$label: $more") { onChange(value + 1) }
    }
}

@Composable
private fun Step(sign: String, label: String, onClick: () -> Unit) {
    val c = Lg.c
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(c.glassFillStrong).border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(sign, style = LgType.window, color = c.ink) }
}
