package com.lexi.akis.stream

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mikrofondaki sabit gürültüyü (trafo uğultusu, fan, hışırtı) ayıklar; oyun sesine uygulanmaz.
 * Sesi frekanslara böler, her frekansın son ~2 saniyedeki en düşük düzeyini gürültü sayar ve yalnızca
 * o düzeye yakın kalan frekansları kısar. Konuşma sürekli değiştiği için gürültü sayılmaz.
 * Gecikmesi [SIZE] örnektir (48 kHz'te ~43 ms). Tek iş parçacığından kullanılır; çalışırken bellek ayırmaz.
 */
internal class Denoiser(rate: Int, private val channels: Int) {
    private val fft = Fft(SIZE)
    private val window = FloatArray(SIZE) { sqrt(0.5 - 0.5 * cos(2 * PI * it / SIZE)).toFloat() }
    private val lines = Array(channels) { Line(rate) }

    /** Sıralı kanallı [pcm]'in ilk [n] örneğini yerinde işler. [level]: 1 normal, 2 güçlü. */
    fun process(pcm: ShortArray, n: Int, level: Int) {
        val floor = if (level >= 2) 0.04f else 0.1f // -28 dB / -20 dB
        val over = if (level >= 2) 3f else 2f
        for (i in 0 until n) {
            val out = lines[i % channels].push(pcm[i].toFloat(), floor, over)
            pcm[i] = out.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private inner class Line(rate: Int) {
        private val input = FloatArray(SIZE)
        private val output = FloatArray(SIZE)
        private var fill = 0
        private val re = FloatArray(SIZE)
        private val im = FloatArray(SIZE)
        private val bins = SIZE / 2 + 1
        private val lowCut = (70f * SIZE / rate).toInt() // konuşmanın altındaki gümbürtü
        private val smooth = FloatArray(bins)
        private val blockMin = FloatArray(bins) { Float.MAX_VALUE }
        private val history = Array(BLOCKS) { FloatArray(bins) { Float.MAX_VALUE } }
        private val prevClean = FloatArray(bins)
        private val blockFrames = max(1, rate / 4 / HOP) // 250 ms
        private var frames = 0
        private var block = 0
        private var first = true

        fun push(x: Float, floor: Float, over: Float): Float {
            val out = output[fill]
            input[SIZE - HOP + fill] = x
            if (++fill == HOP) { fill = 0; frame(floor, over) }
            return out
        }

        private fun frame(floor: Float, over: Float) {
            for (i in 0 until SIZE) { re[i] = input[i] * window[i]; im[i] = 0f }
            fft.run(re, im)
            for (k in 0 until bins) {
                val p = re[k] * re[k] + im[k] * im[k]
                smooth[k] = if (first) p else 0.8f * smooth[k] + 0.2f * p
                if (smooth[k] < blockMin[k]) blockMin[k] = smooth[k]
                var noise = blockMin[k]
                for (h in history) noise = min(noise, h[k])
                noise = noise * over + 1e-3f
                val prior = 0.96f * prevClean[k] / noise + 0.04f * max(p / noise - 1f, 0f)
                val g = if (k < lowCut) floor else max(prior / (1f + prior), floor)
                prevClean[k] = g * g * p
                re[k] *= g; im[k] *= g
                if (k in 1 until SIZE / 2) { re[SIZE - k] = re[k]; im[SIZE - k] = -im[k] }
            }
            first = false
            if (++frames == blockFrames) {
                frames = 0
                blockMin.copyInto(history[block]); block = (block + 1) % BLOCKS
                blockMin.fill(Float.MAX_VALUE)
            }
            // Ters dönüşüm: eşleniği alınıp aynı dönüşüm uygulanır (sonuç gerçel)
            for (i in 0 until SIZE) im[i] = -im[i]
            fft.run(re, im)
            System.arraycopy(output, HOP, output, 0, SIZE - HOP)
            java.util.Arrays.fill(output, SIZE - HOP, SIZE, 0f)
            // Karekök Hann iki kez, %75 örtüşme: pencerelerin toplamı 2
            for (i in 0 until SIZE) output[i] += re[i] * window[i] / (SIZE * 2f)
            System.arraycopy(input, HOP, input, 0, SIZE - HOP)
        }
    }

    companion object { const val SIZE = 2048; private const val HOP = SIZE / 4; private const val BLOCKS = 8 }
}

/** Yerinde karmaşık FFT (uzunluk 2'nin kuvveti). */
internal class Fft(private val n: Int) {
    private val cosT = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
    private val sinT = FloatArray(n / 2) { sin(2 * PI * it / n).toFloat() }

    fun run(re: FloatArray, im: FloatArray) {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) { val r = re[i]; re[i] = re[j]; re[j] = r; val m = im[i]; im[i] = im[j]; im[j] = m }
        }
        var len = 2
        while (len <= n) {
            val half = len / 2; val step = n / len
            var i = 0
            while (i < n) {
                for (k in 0 until half) {
                    val c = cosT[k * step]; val s = -sinT[k * step]
                    val a = i + k; val b = a + half
                    val r = re[b] * c - im[b] * s; val m = re[b] * s + im[b] * c
                    re[b] = re[a] - r; im[b] = im[a] - m
                    re[a] += r; im[a] += m
                }
                i += len
            }
            len *= 2
        }
    }
}
