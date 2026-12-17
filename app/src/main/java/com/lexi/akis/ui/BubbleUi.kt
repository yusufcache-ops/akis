package com.lexi.akis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lexi.akis.stream.Scene

/** Oyunun üstünde duran balon: durum noktası ve yayın süresi. Dokununca menü açılır. */
@Composable
fun BubbleButton(time: String, dot: Color, open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Lg.c
    Column(
        modifier.alpha(if (open) 1f else 0.88f).size(60.dp)
            .shadow(8.dp, CircleShape, ambientColor = Color(0x590E1A33), spotColor = Color(0x590E1A33))
            .clip(CircleShape).background(Color.White.copy(alpha = 0.78f)) // arkası bulanıklaşmadığı için tasarımdan daha opak
            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = "Hızlı kontrol, $time" },
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(dot.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        }
        Text(time, style = LgType.numSm, color = c.ink, maxLines = 1)
    }
}

/** Balon menüsü: durum, mikrofon, sahne seçimi, yayını durdur. */
@Composable
fun BubbleMenu(
    status: String, statusColor: Color, dot: Color, info: String, micOn: Boolean, scene: Scene,
    onMic: () -> Unit, onScene: (Scene) -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier,
) {
    val c = Lg.c
    val shape = RoundedCornerShape(Lg.radiusCard)
    Column(
        modifier.width(256.dp).shadow(18.dp, shape, ambientColor = Color(0x730E1A33), spotColor = Color(0x730E1A33))
            .clip(shape).background(Color.White.copy(alpha = 0.94f)) // arkası bulanıklaşmadığı için tasarımdan daha opak
            .border(1.dp, Color.White.copy(alpha = 0.8f), shape)
            .clickable(enabled = false) {}.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Text(status, style = LgType.section, color = statusColor, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Text(info, style = LgType.numSm.copy(fontSize = LgType.bodySm.fontSize), color = c.inkMuted, maxLines = 1)
        }
        val micShape = RoundedCornerShape(16.dp)
        Row(
            Modifier.fillMaxWidth().height(48.dp).clip(micShape).background(if (micOn) c.glassFillStrong else c.danger.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.85f), micShape).clickable(onClick = onMic).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val tint = if (micOn) c.ink else c.dangerText
            Icon(if (micOn) LgIcons.Mic else LgIcons.MicOff, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(if (micOn) "Mikrofonu sustur" else "Mikrofonu aç", style = LgType.label, color = tint)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sahne", style = LgType.caption, color = c.inkMuted, modifier = Modifier.padding(horizontal = 4.dp))
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(c.glassFillStrong).border(1.dp, c.ink.copy(alpha = 0.06f), CircleShape).padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                listOf(Scene.SCREEN to "Ekran", Scene.BRB to "Ara verdik", Scene.END to "Kapanış").forEach { (value, name) ->
                    val on = scene == value
                    Box(
                        Modifier.weight(1f).height(38.dp).then(if (on) Modifier.shadow(2.dp, CircleShape) else Modifier).clip(CircleShape)
                            .background(if (on) Color.White else Color.Transparent).clickable { onScene(value) }
                            .semantics { selected = on; role = Role.RadioButton },
                        contentAlignment = Alignment.Center,
                    ) { Text(name, style = LgType.caption, color = if (on) c.ink else c.inkMuted, maxLines = 1) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(c.danger).clickable(onClick = onStop),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(LgIcons.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text("Yayını durdur", style = LgType.label, color = Color.White)
        }
    }
}
