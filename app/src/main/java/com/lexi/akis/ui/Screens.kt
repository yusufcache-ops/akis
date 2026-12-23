package com.lexi.akis.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import com.lexi.akis.data.Control
import com.lexi.akis.data.CrashLog
import com.lexi.akis.data.Orientation
import com.lexi.akis.stream.AudioBus
import com.lexi.akis.stream.Health
import com.lexi.akis.stream.Live
import com.lexi.akis.stream.Scene
import com.lexi.akis.stream.levelBars
import com.lexi.akis.stream.Phase
import com.lexi.akis.stream.StreamService
import kotlinx.coroutines.delay
import android.net.Uri
import android.provider.Settings as SysSettings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lexi.akis.BuildConfig
import com.lexi.akis.data.Quality
import com.lexi.akis.data.Settings
import com.lexi.akis.update.UpdateState
import com.lexi.akis.update.Updater

/** Güncelleme durumunu dinler. */
@Composable
fun rememberUpdateState(): UpdateState {
    var s by remember { mutableStateOf(Updater.state) }
    DisposableEffect(Unit) {
        val l: (UpdateState) -> Unit = { s = it }
        Updater.listeners += l
        onDispose { Updater.listeners -= l }
    }
    return s
}

/** Kurulum izni yoksa ayara götürür; varsa indirip kurar. */
fun startUpdate(ctx: android.content.Context) {
    if (!ctx.packageManager.canRequestPackageInstalls()) {
        Toast.makeText(ctx, "Güncellemeyi kurmak için Akış'a izin ver, sonra tekrar dene.", Toast.LENGTH_LONG).show()
        ctx.startActivity(Intent(SysSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
        return
    }
    Updater.install(ctx)
}

/** Yeni sürüm bulununca bir kez "Yenilikler" penceresi; indirme ilerlemesi pencerede görünür. */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    val u = rememberUpdateState()
    var dismissed by rememberSaveable { mutableStateOf(-1) }
    val info = when (u) {
        is UpdateState.Available -> u.info
        is UpdateState.Downloading -> u.info
        is UpdateState.Installing -> u.info
        else -> null
    } ?: return
    if (dismissed == info.code && u is UpdateState.Available) return
    val c = Lg.c
    GlassDialog({ dismissed = info.code }) {
        Text("Yeni sürüm: ${info.name}", style = LgType.window, color = c.ink)
        Text(info.notes.ifBlank { "Bu sürüm için not yazılmamış." }, style = LgType.body, color = c.inkMuted)
        when (u) {
            is UpdateState.Downloading -> Progress("İndiriliyor · %${u.percent}", u.percent / 100f)
            is UpdateState.Installing -> Progress("Kuruluyor…", 1f)
            else -> {
                LgButton("Güncelle", { startUpdate(ctx) }, kind = BtnKind.PRIMARY)
                LgButton("Sonra", { dismissed = info.code }, kind = BtnKind.GHOST)
            }
        }
    }
}

@Composable
private fun Progress(label: String, value: Float) {
    val c = Lg.c
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = LgType.numSm, color = c.inkMuted)
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)).background(c.glassFillStrong)) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(999.dp)).background(c.brand))
        }
    }
}

/** Stüdyo: yayını başlat / durdur, durum ve istatistikler. */
@Composable
fun StudioScreen(onOpenSettings: () -> Unit) {
    val c = Lg.c
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Settings.load(ctx)) }
    fun setAudio(n: Settings) { s = n; n.save(ctx); AudioBus.apply(n) }
    // Balondan değişen ayar (mikrofon) uygulamaya dönünce görünsün
    LifecycleResumeEffect(Unit) { s = Settings.load(ctx); onPauseOrDispose {} }
    val phase = Live.phase

    // Yayın süresi: canlıyken saniyede bir yenilenir
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(phase) { while (phase is Phase.Live) { now = System.currentTimeMillis(); delay(1000) } }
    val elapsed = (phase as? Phase.Live)?.let { android.text.format.DateUtils.formatElapsedTime(((now - it.since) / 1000).coerceAtLeast(0)) } ?: "00:00"

    // İzin sırası: mikrofon ve bildirim -> ekran yakalama -> servis
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data
        if (r.resultCode == Activity.RESULT_OK && data != null) StreamService.start(ctx, data)
        else Toast.makeText(ctx, "Ekran paylaşımına izin verilmedi.", Toast.LENGTH_SHORT).show()
    }
    fun askCapture() = capture.launch(ctx.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if ((s.mic || s.gameAudio) && granted[Manifest.permission.RECORD_AUDIO] == false)
            Toast.makeText(ctx, "Mikrofon izni yok: yayın sessiz gidecek (oyun sesi de bu izni ister).", Toast.LENGTH_LONG).show()
        askCapture()
    }
    fun startStream() {
        val need = buildList {
            if ((s.mic || s.gameAudio) && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.isEmpty()) askCapture() else permissions.launch(need.toTypedArray())
    }
    // Balon ya da katman açıksa ve izni yoksa önce sistemin izin ekranı açılır; dönünce yayın akışı sürer
    val overlay = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!android.provider.Settings.canDrawOverlays(ctx))
            Toast.makeText(ctx, "Üstte gösterme izni verilmedi: yayın hızlı kontrol ve katmanlar olmadan başlar.", Toast.LENGTH_LONG).show()
        startStream()
    }
    fun start() {
        if (s.needsOverlay && !android.provider.Settings.canDrawOverlays(ctx))
            overlay.launch(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        else startStream()
    }

    val (statusText, statusColor, dot) = when (phase) {
        Phase.Idle -> if (s.ready) Triple("Hazır", c.successText, c.success) else Triple("Bağlantı ayarı eksik", c.warningText, c.warning)
        Phase.Connecting -> Triple("Bağlanıyor…", c.warningText, c.warning)
        is Phase.Live -> Triple("Canlı", c.dangerText, c.danger)
        is Phase.Error -> Triple("Bağlantı koptu", c.dangerText, c.danger)
    }
    val subtitle = when (phase) {
        is Phase.Live -> "Canlı · $elapsed"
        Phase.Idle -> if (s.ready) "Hazır" else "Önce bağlantı ayarlarını gir"
        else -> statusText
    }
    Page(subtitle = subtitle) {
        // Yayın kartı: sağ üstte hafif ışık lekesi (hatada kırmızımsı)
        val glow = if (phase is Phase.Error) Color(0x8CFFB3BB) else Color(0x8C6FA4FF)
        Column(Modifier.padding(top = Lg.space5).fillMaxWidth().glass(c, RoundedCornerShape(Lg.radiusCard))
            .drawBehind {
                val r = 130.dp.toPx(); val ctr = androidx.compose.ui.geometry.Offset(size.width - 50.dp.toPx(), 20.dp.toPx())
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(glow, Color.Transparent), ctr, r), r, ctr)
            }.padding(Lg.space5)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(dot)
                Spacer(Modifier.width(8.dp))
                Text(statusText, style = LgType.section, color = statusColor, modifier = Modifier.weight(1f))
                Text("${s.quality.label} · ${s.fps} fps", style = LgType.numSm, color = c.inkMuted)
            }
            Text("Ekran yayını", style = LgType.window, color = c.ink, modifier = Modifier.padding(top = Lg.space4))
            Text("Eggarcade", style = LgType.bodySm, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp))
            // Önizleme: o an sunucuya giden görüntü
            Live.preview?.let { p ->
                val ratio = (Live.frameSize.first.toFloat() / Live.frameSize.second.coerceAtLeast(1)).coerceIn(0.3f, 3f)
                Box(Modifier.padding(top = Lg.space4).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    StreamPreview(p, ratio, (if (ratio < 1f) Modifier.height(220.dp) else Modifier.fillMaxWidth())
                        .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f)
                        .clip(RoundedCornerShape(15.dp)).background(Color(0xFF0E1A33)))
                }
            }
            if (phase is Phase.Error) Text(phase.message, style = LgType.bodySm, color = c.dangerText,
                modifier = Modifier.padding(top = Lg.space3).fillMaxWidth().clip(RoundedCornerShape(Lg.radiusMd))
                    .background(c.danger.copy(alpha = 0.10f)).padding(Lg.space3))
            when {
                Live.busy -> LgButton(if (phase is Phase.Connecting) "Vazgeç" else "Yayını durdur", { StreamService.stop(ctx) },
                    Modifier.padding(top = Lg.space4), kind = BtnKind.DANGER)
                !s.ready -> LgButton("Ayarlara git", onOpenSettings, Modifier.padding(top = Lg.space4), kind = BtnKind.PRIMARY)
                else -> LgButton(if (phase is Phase.Error) "Tekrar dene" else "Yayını başlat", { start() },
                    Modifier.padding(top = Lg.space4), kind = BtnKind.PRIMARY)
            }
        }

        // İstatistikler
        val target = s.videoKbps
        val link = when {
            phase !is Phase.Live -> "—"
            Live.kbps >= target * 7 / 10 -> "İyi"
            Live.kbps >= target * 35 / 100 -> "Orta"
            else -> "Zayıf"
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Süre", elapsed, "dk:sn", Modifier.weight(1f))
            Stat("Bit hızı", if (phase is Phase.Live) Live.kbps.toString() else "—", "kbps", Modifier.weight(1f))
            Stat("Bağlantı", link, "hedef $target", Modifier.weight(1f))
        }
        Live.health?.let { HealthCard(it, live = Live.busy) }

        Text("Sahneler", style = LgType.section, color = c.inkMuted, modifier = Modifier.padding(start = Lg.space3, top = Lg.space6, bottom = Lg.space2))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SceneCard("Ekran", Live.scene == Scene.SCREEN, { Live.scene = Scene.SCREEN }, Modifier.weight(1f)) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B4A8F), Color(0xFF5C8CE8)))).drawBehind {
                    drawOval(Color(0xFF2C9C76), Offset(-20.dp.toPx(), size.height - 26.dp.toPx()), Size(size.width + 30.dp.toPx(), 52.dp.toPx()))
                    drawRoundRect(Color(0xFFFFD25E), Offset(30.dp.toPx(), size.height - 34.dp.toPx()), Size(14.dp.toPx(), 14.dp.toPx()), CornerRadius(4.dp.toPx()))
                    drawCircle(Color(0xFFFFF4C9), 9.dp.toPx(), Offset(size.width - 25.dp.toPx(), 23.dp.toPx()))
                })
            }
            SceneCard("Ara verdik", Live.scene == Scene.BRB, { Live.scene = Scene.BRB }, Modifier.weight(1f)) {
                SceneThumb(LgIcons.Cup, s.brbText, listOf(Color(0xFFEAF1FF), Color(0xFFE3F7F8)), c.brand, c.ink,
                    Modifier.border(1.dp, c.ink.copy(alpha = 0.06f), RoundedCornerShape(15.dp)))
            }
            SceneCard("Kapanış", Live.scene == Scene.END, { Live.scene = Scene.END }, Modifier.weight(1f)) {
                SceneThumb(LgIcons.Flag, s.endText, listOf(Color(0xFF0E1A33), Color(0xFF1E3566)), Color(0xFF9CC0FF), Color(0xFFE6EDFF))
            }
        }

        // Ses: canlıyken seviye çubukları saniyede ~12 kez yenilenir
        var levels by remember { mutableStateOf(0 to 0) }
        val live = phase is Phase.Live
        LaunchedEffect(live) {
            levels = 0 to 0
            while (live) { levels = levelBars(AudioBus.takeGamePeak()) to levelBars(AudioBus.takeMicPeak()); delay(80) }
        }
        Text("Ses", style = LgType.section, color = c.inkMuted, modifier = Modifier.padding(start = Lg.space3, top = Lg.space6, bottom = Lg.space2))
        Column(Modifier.fillMaxWidth().glass(c, RoundedCornerShape(Lg.radiusCard)).padding(horizontal = Lg.space4, vertical = 8.dp)) {
            AudioRow("Oyun sesi", s.gameAudio, s.gameVolume, levels.first.takeIf { live }, LgIcons.Volume, LgIcons.VolumeOff, first = true,
                onToggle = { setAudio(s.copy(gameAudio = !s.gameAudio)) }, onVolume = { setAudio(s.copy(gameVolume = it)) })
            AudioRow("Mikrofon", s.mic, s.micVolume, levels.second.takeIf { live }, LgIcons.Mic, LgIcons.MicOff, first = false,
                onToggle = { setAudio(s.copy(mic = !s.mic)) }, onVolume = { setAudio(s.copy(micVolume = it)) })
        }
    }
}

/** Yayın sağlığı: takılmanın nereden geldiğini söyler. Yayın bitince son yayının özeti olarak kalır. */
@Composable
internal fun HealthCard(h: Health, live: Boolean) {
    val c = Lg.c
    Column(Modifier.padding(top = 10.dp).fillMaxWidth().glass(c, RoundedCornerShape(20.dp)).padding(14.dp)) {
        Text(if (live) "Yayın sağlığı" else "Son yayının sağlığı", style = LgType.caption, color = c.inkFaint)
        Text(h.verdict(), style = LgType.label, color = c.ink, modifier = Modifier.padding(top = 6.dp))
        Text("Ağ yetmedi ${h.network} sn · telefon yetişemedi ${h.phone} sn\nPaket kaybı %${"%.1f".format(java.util.Locale("tr"), h.lossPercent)} · gecikme ${h.rttMs} ms · süre ${h.seconds} sn",
            style = LgType.numSm, color = c.inkMuted, modifier = Modifier.padding(top = 6.dp))
        if (h.micDead > 0) Text("Mikrofon ${h.micDead} sn sustu: başka bir uygulama (oyun) kullanıyordu",
            style = LgType.bodySm, color = c.dangerText, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Sahne kartı: küçük önizleme, ad ve seçiliyse onay işareti. */
@Composable
private fun SceneCard(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier, thumb: @Composable () -> Unit) {
    val c = Lg.c
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.glass(c, shape).border(2.dp, if (selected) c.brand else Color.White.copy(alpha = 0.75f), shape)
            .clickable(onClick = onClick).semantics { this.selected = selected; role = Role.Tab }
            .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 12.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(15.dp))) { thumb() }
            Text(name, style = LgType.section, color = c.ink, maxLines = 1, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
        }
        if (selected) Box(Modifier.align(Alignment.BottomEnd).padding(end = 4.dp).size(20.dp).clip(CircleShape).background(c.brand), contentAlignment = Alignment.Center) {
            Icon(LgIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

/** Hazır sahnenin önizlemesi: zemin, simge ve yayında görünecek yazı. */
@Composable
private fun SceneThumb(icon: ImageVector, text: String, colors: List<Color>, iconColor: Color, textColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(Brush.linearGradient(colors)).padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
        Text(text, style = LgType.section.copy(fontSize = 9.sp, lineHeight = 11.sp), color = textColor, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** 12 çubuklu ses seviyesi: 8 yeşil, 2 sarı, 2 kırmızı. */
@Composable
internal fun LevelBar(level: Int, modifier: Modifier = Modifier) {
    val c = Lg.c
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(12) { i ->
            val color = if (i >= level) c.ink.copy(alpha = 0.14f) else if (i < 8) c.success else if (i < 10) c.warning else c.danger
            Box(Modifier.width(3.dp).height(10.dp).clip(RoundedCornerShape(1.5.dp)).background(color))
        }
    }
}

/** Ses satırı: susturma düğmesi, ad + seviye çubuğu, kaydırıcı, yüzde. level null ise çubuk gizli. */
@Composable
private fun AudioRow(name: String, on: Boolean, volume: Int, level: Int?, iconOn: ImageVector, iconOff: ImageVector,
                     first: Boolean, onToggle: () -> Unit, onVolume: (Int) -> Unit) {
    val c = Lg.c
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(c.divider))
    Row(Modifier.padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (on) c.glassFillStrong else c.danger.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (on) iconOn else iconOff, contentDescription = if (on) "$name sesini kapat" else "$name sesini aç",
                tint = if (on) c.ink else c.dangerText, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 8.dp)) {
            Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = LgType.label, color = c.ink, modifier = Modifier.weight(1f))
                if (level != null && on) LevelBar(level)
            }
            VolumeSlider(name, volume, on, onChange = onVolume)
        }
        Text(if (on) "%$volume" else "Kapalı", style = LgType.version, color = if (on) c.ink else c.dangerText,
            textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 10.dp, top = 8.dp).width(52.dp))
    }
}

/** Tasarımdaki kaydırıcı: 6 dp iz, 22 dp beyaz top, 0–[max]. Dokunma alanı 38 dp. */
@Composable
private fun VolumeSlider(label: String, value: Int, on: Boolean, max: Int = 100, onChange: (Int) -> Unit) {
    val c = Lg.c
    val change by rememberUpdatedState(onChange)
    val thumb = 22.dp
    var width by remember { mutableStateOf(0) }
    val frac = value.coerceIn(0, max) / max.toFloat()
    val fill = if (on) c.brand else Color(0xFFA7B0C4)
    Box(
        Modifier.fillMaxWidth().height(38.dp).onSizeChanged { width = it.width }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(frac, 0f..1f)
                setProgress { change((it * max).roundToInt().coerceIn(0, max)); true }
            }
            .pointerInput(max) {
                fun at(x: Float) = change((((x - thumb.toPx() / 2) / (size.width - thumb.toPx())) * max).roundToInt().coerceIn(0, max))
                detectTapGestures { at(it.x) }
            }
            .pointerInput(max) {
                fun at(x: Float) = change((((x - thumb.toPx() / 2) / (size.width - thumb.toPx())) * max).roundToInt().coerceIn(0, max))
                var x = 0f
                detectHorizontalDragGestures(onDragStart = { x = it.x; at(x) }) { e, d -> e.consume(); x += d; at(x) }
            }
            .drawBehind {
                val h = 6.dp.toPx(); val y = (size.height - h) / 2; val r = CornerRadius(h / 2)
                drawRoundRect(c.ink.copy(alpha = 0.10f), Offset(0f, y), Size(size.width, h), r)
                drawRoundRect(fill, Offset(0f, y), Size(thumb.toPx() / 2 + frac * (size.width - thumb.toPx()), h), r)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset { IntOffset((frac * (width - thumb.toPx())).roundToInt(), 0) }.size(thumb)
            .shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun Stat(label: String, value: String, unit: String, modifier: Modifier) {
    val c = Lg.c
    Column(modifier.glass(c, RoundedCornerShape(Lg.radiusLg), elevation = 8.dp).padding(14.dp)) {
        Text(label, style = LgType.caption, color = c.inkMuted)
        Text(value, style = LgType.numLg, color = c.ink, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
        Text(unit, style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}

/** Ayar grupları: Ayarlar'da kısa bir liste olarak görünür, her biri kendi sayfasında açılır. */
private enum class SettingsGroup(val title: String, val icon: ImageVector) {
    LINK("Bağlantı", LgIcons.Globe), VIDEO("Görüntü", LgIcons.Video), AUDIO("Ses", LgIcons.Volume),
    SCENES("Sahneler", LgIcons.Grid), LAYERS("Katmanlar", LgIcons.Layers), APP("Uygulama", LgIcons.Info),
}

private fun controlName(v: Control) = when (v) { Control.SHAKE -> "Salla"; Control.RING -> "Halka"; Control.BUBBLE -> "Balon" }

/** Liste satırında grubun o anki durumunu özetleyen kısa yazı. */
private fun summary(g: SettingsGroup, s: Settings, crash: Boolean): String = when (g) {
    SettingsGroup.LINK -> s.serverUrl.substringAfter("://").substringBefore('/').ifBlank { "Sunucu girilmedi" } +
        " · " + if (s.streamKey.isBlank()) "anahtar yok" else "anahtar girildi"
    SettingsGroup.VIDEO -> "${s.quality.label} · ${s.fps} fps · ${s.orientation.label} · ${s.videoKbps} kbps"
    SettingsGroup.AUDIO -> when {
        s.gameAudio && s.mic -> "Oyun sesi ve mikrofon"
        s.gameAudio -> "Yalnızca oyun sesi"
        s.mic -> "Yalnızca mikrofon"
        else -> "Ses kapalı"
    } + " · " + if (s.stereo) "Stereo" else "Mono"
    SettingsGroup.SCENES -> "Ara verdik ve Kapanış yazıları"
    SettingsGroup.LAYERS -> (if (!s.bubble) "Hızlı kontrol kapalı" else controlName(s.control)) + " · " + when {
        s.chatUrl.isNotBlank() && s.alertUrl.isNotBlank() -> "sohbet ve uyarı açık"
        s.chatUrl.isNotBlank() -> "sohbet açık"
        s.alertUrl.isNotBlank() -> "uyarı açık"
        else -> "katman yok"
    }
    SettingsGroup.APP -> "Akış ${BuildConfig.VERSION_NAME}" + if (crash) " · hata kaydı var" else ""
}

/** Ayarlar: gruplar listesi; bir gruba dokununca o grubun sayfası açılır. [onDetail] grup sayfası açıkken true verir. */
@Composable
fun SettingsScreen(onDetail: (Boolean) -> Unit = {}) {
    val c = Lg.c
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Settings.load(ctx)) }
    fun set(n: Settings) { s = n; n.save(ctx); AudioBus.apply(n) }
    var crash by remember { mutableStateOf(CrashLog.read(ctx)) }
    var group by remember { mutableStateOf<SettingsGroup?>(null) }
    LaunchedEffect(group) { onDetail(group != null) }
    DisposableEffect(Unit) { onDispose { onDetail(false) } }
    BackHandler(enabled = group != null) { group = null }
    val busyNote = if (Live.busy) "Değişiklikler sonraki yayında geçerli olur" else null

    AnimatedContent(group, transitionSpec = { softSwap() }, label = "ayar grubu") { g ->
        if (g == null) Page(subtitle = busyNote) {
            GlassPanel(Modifier.padding(top = Lg.space5)) {
                SettingsGroup.entries.forEachIndexed { i, item ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Lg.radiusSm)).clickable { group = item }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                            Icon(item.icon, contentDescription = null, tint = c.brandText, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(item.title, style = LgType.label.copy(fontSize = 16.sp, lineHeight = 21.sp), color = c.ink)
                            Text(summary(item, s, crash != null), style = LgType.bodySm, color = c.inkFaint, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                        }
                        Icon(LgIcons.ChevronRight, contentDescription = null, tint = c.inkFaint, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else Page {
            // Grup sayfası: üstteki başlık sekmeleri gizlidir, yerine geri düğmesi ve grup adı gelir
            Box(
                Modifier.padding(top = 28.dp).size(48.dp).glass(c, CircleShape).clickable { group = null },
                contentAlignment = Alignment.Center,
            ) { Icon(LgIcons.Back, contentDescription = "Ayarlar'a dön", tint = c.ink, modifier = Modifier.size(22.dp)) }
            Text(g.title, style = LgType.title, color = c.ink, modifier = Modifier.padding(start = Lg.space3, top = Lg.space5))
            if (busyNote != null) Text(busyNote, style = LgType.section, color = c.inkMuted, modifier = Modifier.padding(start = Lg.space3, top = 8.dp))
            when (g) {
                SettingsGroup.LINK -> {
                    Section("Sunucu") {
                        LgTextField("Sunucu adresi", s.serverUrl, { set(s.copy(serverUrl = it.trim())) },
                            placeholder = Settings.DEFAULT_SERVER, keyboardType = KeyboardType.Uri)
                        LgTextField("Yayın anahtarı", s.streamKey, { set(s.copy(streamKey = it.trim())) }, Modifier.padding(top = Lg.space3),
                            placeholder = "Eggarcade'deki yayın anahtarı", password = true)
                    }
                    Section("Bağlantı kopması") {
                        ToggleRow("Bağlantı koparsa yeniden bağlan", s.reconnect) { set(s.copy(reconnect = it)) }
                    }
                }
                SettingsGroup.VIDEO -> {
                    Section("Temel") {
                        FieldLabel("Kalite")
                        ChipRow(Quality.entries, s.quality, { it.label }) { set(s.copy(quality = it)) }
                        FieldLabel("Kare hızı")
                        ChipRow(Settings.FPS, s.fps, { "$it fps" }) { set(s.copy(fps = it)) }
                        FieldLabel("Yön")
                        ChipRow(Orientation.entries, s.orientation, { it.label }) { set(s.copy(orientation = it)) }
                        if (s.orientation == Orientation.AUTO) Text("Telefonu çevirince yayın da döner",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                        FieldLabel("İnternet zorlanınca")
                        ChipRow(listOf(true, false), s.smooth, { if (it) "Akıcı kalsın" else "Net kalsın" }) { set(s.copy(smooth = it)) }
                        Text(if (s.smooth) "Görüntü kısa süre bulanıklaşabilir, daha az takılır" else "Görüntü net kalır ama takılabilir",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                    }
                    Section("Gelişmiş") {
                        val auto = Settings.recommendedKbps(s.quality, s.fps)
                        LgTextField("Bit hızı (kbps)", if (s.videoKbpsCustom > 0) s.videoKbpsCustom.toString() else "",
                            { t -> set(s.copy(videoKbpsCustom = t.filter(Char::isDigit).take(5).toIntOrNull() ?: 0)) },
                            placeholder = "Otomatik: $auto", keyboardType = KeyboardType.Number)
                        Text("Boş bırakırsan otomatik. Geçerli aralık ${Settings.MIN_KBPS}–${Settings.MAX_KBPS}; şu an ${s.videoKbps} kbps",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                        ToggleRow("Sabit bit hızı (CBR)", s.cbr, desc = "Ağ zayıflasa da bit hızı düşürülmez") { set(s.copy(cbr = it)) }
                        FieldLabel("Anahtar kare aralığı")
                        ChipRow(Settings.KEYFRAME_SEC, s.keyframeSec, { if (it == 0) "Otomatik" else "$it sn" }) { set(s.copy(keyframeSec = it)) }
                    }
                }
                SettingsGroup.AUDIO -> {
                    Section("Kaynaklar") {
                        ToggleRow("Oyun sesi", s.gameAudio) { set(s.copy(gameAudio = it)) }
                        ToggleRow("Mikrofon", s.mic) { set(s.copy(mic = it)) }
                        FieldLabel("Mikrofon gürültü engelleme")
                        ChipRow(listOf(0, 1, 2), s.noise, { listOf("Kapalı", "Normal", "Güçlü")[it] }) { set(s.copy(noise = it)) }
                        Text("Trafo uğultusu, fan gibi sabit sesleri kısar; oyun sesine dokunmaz. Yayındayken de değişir",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                    }
                    SoundTestSection(s)
                    Section("Gelişmiş") {
                        FieldLabel("Ses kanalı")
                        ChipRow(listOf(false, true), s.stereo, { if (it) "Stereo" else "Mono" }) { set(s.copy(stereo = it)) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f)) { FieldLabel("Ses bit hızı") }
                            Text(if (s.audioKbps == 0) "Otomatik" else "${s.audioKbps} kbps", style = LgType.version, color = c.ink)
                        }
                        VolumeSlider("Ses bit hızı", s.audioKbps / Settings.AUDIO_STEP, true, max = Settings.MAX_AUDIO_KBPS / Settings.AUDIO_STEP) {
                            set(s.copy(audioKbps = it * Settings.AUDIO_STEP))
                        }
                        Text("En sol otomatik, en sağ ${Settings.MAX_AUDIO_KBPS} kbps (Opus'un üst sınırı)", style = LgType.numSm, color = c.inkFaint)
                        FieldLabel("Mikrofon modu")
                        ChipRow(listOf(false, true), s.micRaw, { if (it) "Ham" else "Standart" }) { set(s.copy(micRaw = it)) }
                        Text(if (s.micRaw) "Ham: yankı ve gürültü süzgeci yok, ses olduğu gibi gider" else "Standart: telefonun yankı ve gürültü süzgeci açık",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                        MicShareRow(s, ::set)
                    }
                }
                SettingsGroup.SCENES -> Section("Sahne yazıları") {
                    LgTextField("\"Ara verdik\" yazısı", s.brbText, { set(s.copy(brbText = it)) })
                    LgTextField("\"Kapanış\" yazısı", s.endText, { set(s.copy(endText = it)) }, Modifier.padding(top = Lg.space3))
                }
                SettingsGroup.LAYERS -> {
                    Section("Hızlı kontrol") {
                        ToggleRow("Hızlı kontrol", s.bubble, desc = "Oyunun üstünde: sustur, sahne değiştir, durdur") { set(s.copy(bubble = it)) }
                        if (s.bubble) {
                            FieldLabel("Görünüm")
                            ChipRow(Control.entries, s.control, { controlName(it) }) { set(s.copy(control = it)) }
                            Text(when (s.control) {
                                Control.SHAKE -> "Ekranda hiçbir şey durmaz. Oyundayken telefonu salla, panel altta açılır; ekranın başka bir yerine dokununca kapanır"
                                Control.RING -> "Halkaya dokununca panel açılır. Kırmızı: canlı, sarı: mikrofon kapalı, mavi: bağlanıyor"
                                Control.BUBBLE -> "Balon sürüklenebilir, dokununca menü açılır"
                            },
                                style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                            if (s.control == Control.SHAKE) ShakeTry(s, ::set)
                            if (s.control == Control.RING) RingFit(s, ::set)
                        }
                    }
                    Section("Yayın katmanları") {
                        LgTextField("Sohbet katmanı adresi", s.chatUrl, { set(s.copy(chatUrl = it.trim())) },
                            placeholder = "Boşsa kapalı", keyboardType = KeyboardType.Uri)
                        LgTextField("Yayın uyarıları adresi", s.alertUrl, { set(s.copy(alertUrl = it.trim())) }, Modifier.padding(top = Lg.space3),
                            placeholder = "Boşsa kapalı", keyboardType = KeyboardType.Uri)
                        Text("Katmanlar yayında oyunun üstünde görünür: sohbet sol altta, uyarılar üst ortada",
                            style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space2))
                    }
                }
                SettingsGroup.APP -> {
                    Section("Güncelleme") { UpdateSection() }
                    // Çökme olduysa dökümü buradan kopyalanır
                    crash?.let { text ->
                        Section("Hata kaydı") {
                            Text("Son çökmenin kaydı var", style = LgType.bodySm, color = c.dangerText)
                            Row(Modifier.padding(top = Lg.space2), horizontalArrangement = Arrangement.spacedBy(Lg.space2)) {
                                LgButton("Hatayı kopyala", {
                                    val ok = runCatching { ctx.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Akış hata", text)) }.isSuccess
                                    Toast.makeText(ctx, if (ok) "Kopyalandı" else "Kopyalanamadı", Toast.LENGTH_SHORT).show()
                                })
                                LgButton("Sil", { CrashLog.clear(ctx); crash = null }, kind = BtnKind.GHOST)
                            }
                        }
                    }
                    Text("Akış ${BuildConfig.VERSION_NAME}", style = LgType.numSm, color = c.inkFaint, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = Lg.space5))
                }
            }
        }
    }
}

@Composable
private fun UpdateSection() {
    val c = Lg.c
    val ctx = LocalContext.current
    val u = rememberUpdateState()
    val status = when (u) {
        UpdateState.Checking -> "Denetleniyor…"
        UpdateState.UpToDate -> "Güncel sürümü kullanıyorsun"
        UpdateState.Failed -> "Denetlenemedi, internet bağlantını kontrol et"
        is UpdateState.Available -> "Yeni sürüm hazır: ${u.info.name}"
        is UpdateState.Downloading -> "İndiriliyor · %${u.percent}"
        is UpdateState.Installing -> "Kuruluyor…"
        UpdateState.Idle -> "Sürüm ${BuildConfig.VERSION_NAME}"
    }
    Text(status, style = LgType.bodySm, color = c.inkMuted, modifier = Modifier.padding(bottom = 6.dp))
    val busy = u is UpdateState.Checking || u is UpdateState.Downloading || u is UpdateState.Installing
    LgButton(if (u is UpdateState.Available) "Güncelle" else "Güncellemeleri denetle", {
        if (u is UpdateState.Available) startUpdate(ctx) else Updater.check(force = true)
    }, kind = BtnKind.PRIMARY, enabled = !busy)
}
