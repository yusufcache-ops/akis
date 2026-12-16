package com.lexi.akis.ui

import android.content.Intent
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

/** Stüdyo: yayın burada yönetilecek (2. adım). Şimdilik bağlantı özeti. */
@Composable
fun StudioScreen(onOpenSettings: () -> Unit) {
    val c = Lg.c
    val ctx = LocalContext.current
    val s = remember { Settings.load(ctx) }
    Page(title = "Stüdyo", subtitle = if (s.ready) "Hazır" else "Önce bağlantı ayarlarını gir") {
        // Yayın kartı: sağ üstte hafif mavi ışık lekesi
        Column(Modifier.padding(top = Lg.space5).fillMaxWidth().glass(c, RoundedCornerShape(Lg.radiusCard))
            .drawBehind {
                val r = 130.dp.toPx(); val ctr = androidx.compose.ui.geometry.Offset(size.width - 50.dp.toPx(), 20.dp.toPx())
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x8C6FA4FF), Color.Transparent), ctr, r), r, ctr)
            }.padding(Lg.space5)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(if (s.ready) c.success else c.warning)
                Spacer(Modifier.width(8.dp))
                Text(if (s.ready) "Hazır" else "Bağlantı ayarı eksik", style = LgType.section, color = if (s.ready) c.successText else c.warningText, modifier = Modifier.weight(1f))
                Text("${s.quality.label} · ${s.fps} fps", style = LgType.numSm, color = c.inkMuted)
            }
            Text("Ekran yayını", style = LgType.window, color = c.ink, modifier = Modifier.padding(top = Lg.space4))
            Text("Eggarcade", style = LgType.bodySm, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp))
            if (s.ready) LgButton("Yayını başlat", {
                Toast.makeText(ctx, "Yayın bir sonraki adımda eklenecek.", Toast.LENGTH_SHORT).show()
            }, Modifier.padding(top = Lg.space4), kind = BtnKind.PRIMARY)
            else LgButton("Ayarlara git", onOpenSettings, Modifier.padding(top = Lg.space4), kind = BtnKind.PRIMARY)
        }
    }
}

/** Ayarlar: her değişiklik anında kaydedilir. */
@Composable
fun SettingsScreen() {
    val c = Lg.c
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Settings.load(ctx)) }
    fun set(n: Settings) { s = n; n.save(ctx) }

    Page(title = "Ayarlar") {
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
