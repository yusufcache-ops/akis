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
import com.lexi.akis.stream.Live
import com.lexi.akis.stream.Phase
import com.lexi.akis.stream.StreamService
import kotlinx.coroutines.delay
import android.net.Uri
import android.provider.Settings as SysSettings
import android.widget.Toast
import androidx.compose.foundation.background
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
    val s = remember { Settings.load(ctx) }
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
        if (s.mic && granted[Manifest.permission.RECORD_AUDIO] == false)
            Toast.makeText(ctx, "Mikrofon izni yok: yayın sessiz gidecek.", Toast.LENGTH_LONG).show()
        askCapture()
    }
    fun start() {
        val need = buildList {
            if (s.mic && ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.isEmpty()) askCapture() else permissions.launch(need.toTypedArray())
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
    Page(title = "Stüdyo", subtitle = subtitle) {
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

/** Ayarlar: her değişiklik anında kaydedilir. */
@Composable
fun SettingsScreen() {
    val c = Lg.c
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Settings.load(ctx)) }
    fun set(n: Settings) { s = n; n.save(ctx) }

    Page(title = "Ayarlar", subtitle = if (Live.busy) "Değişiklikler sonraki yayında geçerli olur" else null) {
        Section("Bağlantı") {
            LgTextField("Sunucu adresi", s.serverUrl, { set(s.copy(serverUrl = it.trim())) },
                placeholder = Settings.DEFAULT_SERVER, keyboardType = KeyboardType.Uri)
            LgTextField("Yayın anahtarı", s.streamKey, { set(s.copy(streamKey = it.trim())) }, Modifier.padding(top = Lg.space3),
                placeholder = "Eggarcade'deki yayın anahtarı", password = true)
        }
        Section("Görüntü") {
            FieldLabel("Kalite")
            ChipRow(Quality.entries, s.quality, { it.label }) { set(s.copy(quality = it)) }
            FieldLabel("Kare hızı")
            ChipRow(Settings.FPS, s.fps, { "$it fps" }) { set(s.copy(fps = it)) }
            FieldLabel("Yön")
            ChipRow(listOf(true, false), s.portrait, { if (it) "Dikey" else "Yatay" }) { set(s.copy(portrait = it)) }
            Text("Bit hızı: ${s.videoKbps} kbps", style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = Lg.space3))
        }
        Section("Ses") {
            ToggleRow("Oyun sesi", s.gameAudio) { set(s.copy(gameAudio = it)) }
            ToggleRow("Mikrofon", s.mic) { set(s.copy(mic = it)) }
        }
        Section("Yayın sırasında") {
            ToggleRow("Hızlı kontrol balonu", s.bubble, desc = "Oyunun üstünde: sustur, sahne değiştir, durdur") { set(s.copy(bubble = it)) }
            ToggleRow("Bağlantı koparsa yeniden bağlan", s.reconnect) { set(s.copy(reconnect = it)) }
            LgTextField("\"Ara verdik\" yazısı", s.brbText, { set(s.copy(brbText = it)) }, Modifier.padding(top = Lg.space3))
            LgTextField("\"Kapanış\" yazısı", s.endText, { set(s.copy(endText = it)) }, Modifier.padding(top = Lg.space3))
        }
        Section("Uygulama") { UpdateSection() }
        Text("Akış ${BuildConfig.VERSION_NAME}", style = LgType.numSm, color = c.inkFaint, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = Lg.space5))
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
