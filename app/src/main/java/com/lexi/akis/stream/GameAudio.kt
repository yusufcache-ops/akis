package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.util.Log

/**
 * Oyunun (cihazın) sesini yakalar: [channels] kanal (1 ya da 2, örnekler sıralı), 16 bit, [rate] Hz.
 * Ayrı bir iş parçacığı okur; karıştırıcı [read] ile çeker.
 * Mikrofon izni ister (Android kuralı) ve ekran paylaşımının MediaProjection'ını kullanır.
 */
@SuppressLint("MissingPermission")
internal class GameAudio(projection: MediaProjection, val rate: Int, val channels: Int) {
    private val record: AudioRecord
    private val jitter = JitterBuffer(cushion = rate * 40 / 1000 * channels, max = rate * 200 / 1000 * channels)
    @Volatile private var running = true
    private val thread: Thread

    init {
        val config = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val mask = if (channels == 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(mask)
            .build()
        val min = AudioRecord.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT)
        record = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(min, rate / 10 * 2 * channels)) // en az 100 ms
            .setAudioPlaybackCaptureConfig(config)
            .build()
        record.startRecording()
        thread = Thread({
            val chunk = ShortArray(rate / 100 * channels) // 10 ms
            while (running) {
                val n = record.read(chunk, 0, chunk.size)
                if (n > 0) jitter.write(chunk, n)
                else if (n < 0) { Log.w(TAG, "Oyun sesi okunamadı: $n"); break }
            }
        }, "akis-oyun-sesi").apply { start() }
    }

    /** dst'nin ilk n örneğini doldurur; veri yoksa sessizlik. */
    fun read(dst: ShortArray, n: Int): Boolean = jitter.read(dst, n)

    fun stop() {
        running = false
        runCatching { record.stop() }
        runCatching { thread.join(500) }
        runCatching { record.release() }
    }

    private companion object { const val TAG = "Akis" }
}
