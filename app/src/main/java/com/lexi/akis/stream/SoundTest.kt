package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max

/**
 * Yayın açmadan mikrofon denemesi: kısa bir kayıt alır, sonra yayındaki gürültü engelleme ve
 * seviye ayarıyla çalar. Kayıt ham tutulur; aynı kayıt farklı ayarlarla yeniden dinlenebilir.
 */
internal object SoundTest {
    const val RATE = 48000
    const val SECONDS = 10

    /** Yayındaki mikrofon kaynağıyla kaydeder. İptal edilirse kayıt bırakılır. Mikrofon izni şart. */
    @SuppressLint("MissingPermission")
    suspend fun record(raw: Boolean, stereo: Boolean, onProgress: (secondsLeft: Int, peak: Int) -> Unit): ShortArray = withContext(Dispatchers.IO) {
        val ch = if (stereo) 2 else 1
        val mask = if (stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val min = AudioRecord.getMinBufferSize(RATE, mask, AudioFormat.ENCODING_PCM_16BIT)
        val source = if (raw) MediaRecorder.AudioSource.MIC else MediaRecorder.AudioSource.VOICE_COMMUNICATION
        val rec = AudioRecord(source, RATE, mask, AudioFormat.ENCODING_PCM_16BIT, max(min, RATE / 5 * 2 * ch))
        // Standart modda yayındaki gibi telefonun kendi süzgeçleri açılır
        val effects = if (raw) emptyList() else listOfNotNull(
            runCatching { AcousticEchoCanceler.create(rec.audioSessionId) }.getOrNull(),
            runCatching { NoiseSuppressor.create(rec.audioSessionId) }.getOrNull(),
        ).onEach { e -> runCatching { e.enabled = true } }
        try {
            check(rec.state == AudioRecord.STATE_INITIALIZED) { "Mikrofon açılamadı" }
            rec.startRecording()
            check(rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Mikrofon açılamadı" }
            val pcm = ShortArray(RATE * SECONDS * ch)
            val chunk = RATE / 12 * ch
            var at = 0
            while (at < pcm.size) {
                currentCoroutineContext().ensureActive()
                val n = rec.read(pcm, at, minOf(chunk, pcm.size - at))
                check(n > 0) { "Mikrofon okunamadı" }
                var peak = 0
                for (i in at until at + n) peak = max(peak, abs(pcm[i].toInt()))
                at += n
                onProgress(SECONDS - at / (RATE * ch), peak)
            }
            pcm
        } finally {
            effects.forEach { runCatching { it.release() } }
            runCatching { rec.stop() }
            rec.release()
        }
    }

    /** Kaydı yayındaki işlemlerden geçirir: gürültü engelleme, mikrofon seviyesi. Kaydın kendisi değişmez. */
    fun process(pcm: ShortArray, channels: Int, noise: Int, gain: Float): ShortArray {
        val out = pcm.copyOf()
        if (noise > 0) Denoiser(RATE, channels).process(out, out.size, noise)
        mix(out, null, out.size, gain, 0f, IntArray(2))
        return out
    }

    /**
     * Ortam sesinin düzeyi (dBFS; 0 en yüksek): kaydın en sessiz onda birlik kısmı, yani konuşmadığın anlar.
     * Baştaki saniye sayılmaz (süzgeçler oturur). Tam sessizlikte -96 döner.
     */
    fun ambientDb(pcm: ShortArray, channels: Int): Int {
        val block = RATE / 10 * channels
        val powers = (RATE * channels until pcm.size - block + 1 step block).map { from ->
            var sum = 0.0
            for (i in from until from + block) sum += pcm[i].toDouble() * pcm[i]
            sum / block
        }.sorted()
        if (powers.isEmpty()) return -96
        val p = powers[powers.size / 10] / (32768.0 * 32768.0)
        return if (p <= 0) -96 else Math.round(10 * log10(p)).toInt().coerceIn(-96, 0)
    }

    /** Baştan sona çalar; iptal edilirse hemen susar. */
    suspend fun play(pcm: ShortArray, channels: Int, onPeak: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val mask = if (channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val min = AudioTrack.getMinBufferSize(RATE, mask, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(mask).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(max(min, RATE / 5 * 2 * channels))
            .build()
        try {
            track.play()
            val chunk = RATE / 12 * channels
            var at = 0
            while (at < pcm.size) {
                currentCoroutineContext().ensureActive()
                val n = track.write(pcm, at, minOf(chunk, pcm.size - at))
                check(n > 0) { "Ses çalınamadı" }
                var peak = 0
                for (i in at until at + n) peak = max(peak, abs(pcm[i].toInt()))
                at += n
                onPeak(peak)
            }
            kotlinx.coroutines.delay(250) // tampondaki son parça duyulsun
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
        }
    }
}
