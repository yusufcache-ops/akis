package com.lexi.akis.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lexi.akis.data.Settings
import com.lexi.akis.stream.Live
import com.lexi.akis.stream.SoundTest
import com.lexi.akis.stream.gain
import com.lexi.akis.stream.levelBars
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TestStep { IDLE, RECORDING, PLAYING }

/** Ayarlar > Ses'teki ses testi: 10 saniye kaydeder, seçili gürültü engelleme ayarıyla çalar. */
@Composable
fun SoundTestSection(s: Settings) {
    val c = Lg.c
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // Kayıt sürerken değişen ayar da geçerli olsun
    val now by rememberUpdatedState(s)
    var step by remember { mutableStateOf(TestStep.IDLE) }
    var left by remember { mutableIntStateOf(0) }
    var peak by remember { mutableIntStateOf(0) }
    var recording by remember { mutableStateOf<ShortArray?>(null) }
    var channels by remember { mutableIntStateOf(1) }
    var ambient by remember { mutableStateOf<Pair<Int, Int?>?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    /** Süren kayıt/çalma varsa durdurur, sonra yenisini başlatır. */
    fun run(to: TestStep, work: suspend () -> Unit) {
        val old = job
        job = scope.launch {
            old?.cancel(); old?.join()
            step = to; peak = 0
            try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Toast.makeText(ctx, "Ses testi yapılamadı: ${e.message}", Toast.LENGTH_LONG).show()
            } finally { step = TestStep.IDLE; peak = 0 }
        }
    }
    /** Kaydı seçili ayarla işler ve ortam sesini ölçer; ölçüm mikrofon seviyesinden bağımsızdır. */
    suspend fun prepare(raw: ShortArray): ShortArray {
        val noise = now.noise
        val clean = withContext(Dispatchers.Default) { SoundTest.process(raw, channels, noise, 1f) }
        ambient = withContext(Dispatchers.Default) { SoundTest.ambientDb(raw, channels) to if (noise > 0) SoundTest.ambientDb(clean, channels) else null }
        return clean
    }
    suspend fun playNow() {
        val raw = recording ?: return
        step = TestStep.PLAYING
        val clean = prepare(raw)
        val out = withContext(Dispatchers.Default) { SoundTest.process(clean, channels, 0, gain(true, now.micVolume)) }
        SoundTest.play(out, channels) { peak = it }
    }
    fun record() = run(TestStep.RECORDING) {
        recording = null; ambient = null; left = SoundTest.SECONDS
        channels = if (s.stereo) 2 else 1
        recording = SoundTest.record(s.micRaw, s.stereo) { sec, p -> left = sec; peak = p }
        playNow()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) record() else Toast.makeText(ctx, "Ses testi için mikrofon izni gerekli.", Toast.LENGTH_LONG).show()
    }
    // Dinlerken gürültü ayarı değişirse aynı kayıt yeni ayarla baştan çalar
    var playedNoise by remember { mutableIntStateOf(s.noise) }
    LaunchedEffect(s.noise) {
        if (playedNoise != s.noise) { playedNoise = s.noise; 
            if (step == TestStep.PLAYING) run(TestStep.PLAYING) { playNow() } else if (step == TestStep.IDLE) recording?.let { prepare(it) }
        }
    }
    // Uygulamadan çıkınca ya da yayın başlayınca test durur
    LifecycleResumeEffect(Unit) { onPauseOrDispose { job?.cancel() } }
    LaunchedEffect(Live.busy) { if (Live.busy) job?.cancel() }

    Section("Ses testi") {
        Text(
            when {
                Live.busy -> "Yayın sürerken test yapılamaz"
                step == TestStep.RECORDING && left > SoundTest.SECONDS - 3 -> "Kaydediliyor: şimdi sus, ortam ölçülüyor · $left sn"
                step == TestStep.RECORDING -> "Kaydediliyor: şimdi konuş · $left sn"
                step == TestStep.PLAYING -> "Çalıyor: yukarıdan gürültü ayarını değiştirip farkı dinle"
                else -> "10 saniye kaydeder, sonra sesini sana dinletir: ilk 3 saniye sus, sonra konuş"
            },
            style = LgType.bodySm, color = c.inkMuted,
        )
        if (step != TestStep.IDLE) LevelBar(levelBars(peak), Modifier.padding(top = Lg.space3))
        ambient?.let { (before, after) ->
            Row(Modifier.fillMaxWidth().padding(top = Lg.space3), verticalAlignment = Alignment.CenterVertically) {
                Text("Ortam sesi", style = LgType.label, color = c.ink, modifier = Modifier.weight(1f))
                Text(if (after != null) "$before → $after dB" else "$before dB", style = LgType.version, color = c.ink)
            }
            Text("Ne kadar düşükse o kadar sessiz: -60 dB, -40 dB'den sessizdir", style = LgType.numSm, color = c.inkFaint, modifier = Modifier.padding(top = 4.dp))
        }
        Row(Modifier.padding(top = Lg.space3), horizontalArrangement = Arrangement.spacedBy(Lg.space2)) {
            if (step != TestStep.IDLE) LgButton("Durdur", { job?.cancel() }, Modifier.weight(1f), kind = BtnKind.DANGER)
            else {
                LgButton(if (recording == null) "Testi başlat" else "Yeniden kaydet", {
                    if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) record()
                    else permission.launch(Manifest.permission.RECORD_AUDIO)
                }, Modifier.weight(1f), kind = if (recording == null) BtnKind.PRIMARY else BtnKind.GLASS, enabled = !Live.busy)
                if (recording != null) LgButton("Dinle", { run(TestStep.PLAYING) { playNow() } }, Modifier.weight(1f), kind = BtnKind.GLASS, enabled = !Live.busy)
            }
        }
    }
}
