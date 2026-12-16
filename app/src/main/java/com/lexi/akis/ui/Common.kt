package com.lexi.akis.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Segment düğmesi: seçili olan beyaz ve hafif gölgeli. */
@Composable
fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lg.c
    val bg by animateColorAsState(if (selected) Color.White else Color.Transparent, tween(Lg.durBase), label = "secim")
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.height(40.dp).alpha(if (enabled) 1f else 0.4f)
            .then(if (selected) Modifier.shadow(4.dp, RoundedCornerShape(999.dp), ambientColor = Color(0x402F6BF0), spotColor = Color(0x402F6BF0)) else Modifier)
            .clip(RoundedCornerShape(999.dp)).background(bg)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = LgType.section, color = if (selected) c.ink else c.inkMuted, maxLines = 1) }
}

/** One UI segment grubu: opak cam zemin içinde seçenekler. perRow'dan fazlası alt satıra iner. */
@Composable
fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, perRow: Int = options.size,
                enabled: (T) -> Boolean = { true }, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Lg.space2), modifier = Modifier.padding(top = 4.dp)) {
        options.chunked(perRow).forEach { row ->
            Row(
                Modifier.fillMaxWidth().glass(Lg.c, RoundedCornerShape(999.dp), strong = true).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { o -> Chip(label(o), o == selected, Modifier.weight(1f), enabled(o)) { onSelect(o) } }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 40dp yuvarlak cam ikon butonu. */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val c = Lg.c
    Box(
        Modifier.size(40.dp).glass(c, RoundedCornerShape(999.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp)) }
}

/** Hap şeklinde küçük durum etiketi. */
@Composable
fun Badge(text: String, color: Color? = null) {
    val c = Lg.c
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier.height(22.dp)
            .then(if (color != null) Modifier.background(color.copy(alpha = 0.18f), shape) else Modifier.background(c.glassFillStrong, shape).border(1.dp, c.glassBorder, shape))
            .padding(horizontal = Lg.space2),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = LgType.caption.copy(letterSpacing = LgType.label.letterSpacing), color = color ?: c.inkMuted) }
}

/** Cam pencere (onay, yeniden adlandırma). */
@Composable
fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Lg.c
    // One UI: alttan açılan pencere, kenarlardan 12 dp
    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        // Pencere dışına dokununca kapanır; alttaki hareket çubuğundan uzak durur
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 28.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.fillMaxWidth().shadow(24.dp, RoundedCornerShape(Lg.radiusXl), ambientColor = Color(0x590E1A33), spotColor = Color(0x590E1A33))
                    .clip(RoundedCornerShape(Lg.radiusXl)).background(Color(0xFFFAFBFE)) // opak: arkadaki yazılar karışmasın
                    .border(1.dp, Color.White, RoundedCornerShape(Lg.radiusXl))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(Lg.space6),
                verticalArrangement = Arrangement.spacedBy(Lg.space3),
                content = content,
            )
        }
    }
}

/** İzin satırı: durum ve gerekiyorsa "İzin ver" butonu. */
@Composable
fun PermissionRow(title: String, desc: String, ok: Boolean, onGrant: (() -> Unit)?) {
    val c = Lg.c
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (ok) c.brandDeep else c.glassFillStrong),
            contentAlignment = Alignment.Center,
        ) { if (ok) Icon(LgIcons.Check, contentDescription = "Verildi", tint = c.onBrandDeep, modifier = Modifier.size(14.dp)) }
        Spacer(Modifier.width(Lg.space3))
        Column(Modifier.weight(1f)) {
            Text(title, style = LgType.body, color = c.ink)
            Text(desc, style = LgType.bodySm, color = c.inkMuted)
        }
        if (!ok && onGrant != null) {
            Spacer(Modifier.width(Lg.space2))
            Box(
                Modifier.height(34.dp).clip(RoundedCornerShape(999.dp)).background(c.brandSolid).clickable(onClick = onGrant)
                    .padding(horizontal = Lg.space3),
                contentAlignment = Alignment.Center,
            ) { Text("İzin ver", style = LgType.label, color = c.onBrand) }
        }
    }
}

/** Kayıt rengi (kırmızı nokta). */
val RecRed = Color(0xFFF43F5E)

/**
 * Süre yazısı (00:00): JetBrains Mono'da iki nokta rakamlara göre aşağıda durur;
 * rakamların ortasına gelsin diye yukarı kaydırılır.
 */
fun timeText(text: String) = androidx.compose.ui.text.buildAnnotatedString {
    text.forEach { ch ->
        if (ch == ':') {
            pushStyle(androidx.compose.ui.text.SpanStyle(baselineShift = androidx.compose.ui.text.style.BaselineShift(0.09f)))
            append(ch)
            pop()
        } else append(ch)
    }
}

// --- CastPocket için Bara bileşenlerinden eklenenler ---

/** Bara'nın aç/kapa düğmesi (Ana sayfa düzeni penceresindeki gibi). */
@Composable
fun LgToggle(on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lg.c
    val x by androidx.compose.animation.core.animateDpAsState(if (on) 21.dp else 3.dp, tween(Lg.durFast), label = "toggle")
    val bg by animateColorAsState(if (on) c.brand else c.track, tween(Lg.durBase), label = "toggleBg")
    Box(
        Modifier.width(44.dp).height(26.dp).clip(RoundedCornerShape(13.dp)).background(bg)
            .alpha(if (enabled) 1f else 0.4f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.padding(start = x).size(20.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** Ayar satırı: başlık ve sağda aç/kapa. Satırın tamamına dokunmak da değiştirir. */
@Composable
fun ToggleRow(title: String, on: Boolean, desc: String? = null, onChange: (Boolean) -> Unit) {
    val c = Lg.c
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Lg.radiusSm)).clickable { onChange(!on) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = LgType.body, color = c.ink)
            if (desc != null) Text(desc, style = LgType.bodySm, color = c.inkFaint)
        }
        Spacer(Modifier.width(Lg.space3))
        LgToggle(on) { onChange(!on) }
    }
}

/** Panel içi alan etiketi. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    Text(text, style = LgType.bodySm, color = color ?: Lg.c.inkMuted, modifier = modifier.padding(top = Lg.space3, bottom = 2.dp))
}

/** Bölüm: üstte büyük harf başlık, altında cam panel. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Lg.space5)) {
        Caption(title, Modifier.padding(start = Lg.space3, bottom = Lg.space2))
        GlassPanel(content = content)
    }
}

/** Bara mavisiyle kaydırıcı. */
@Composable
fun LgSlider(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, onChange: (Float) -> Unit) {
    val c = Lg.c
    androidx.compose.material3.Slider(
        value = value, onValueChange = onChange, valueRange = range, steps = steps,
        colors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = Color.White, activeTrackColor = c.brand, inactiveTrackColor = c.track,
            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
        ),
    )
}

/** Listedeki bir satır: ikon, başlık, sağda değer / ok. */
@Composable
fun ListRow(icon: ImageVector, title: String, value: String? = null, tint: Color? = null, onClick: () -> Unit) {
    val c = Lg.c
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Lg.radiusSm)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: c.brandText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = LgType.body, color = c.ink, modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = LgType.bodySm, color = c.inkMuted, maxLines = 1)
        Icon(LgIcons.ChevronRight, contentDescription = null, tint = c.inkFaint, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Lg.c.glassBorder))
}
