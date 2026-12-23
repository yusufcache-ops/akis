package com.lexi.akis.stream

import com.lexi.akis.data.Settings
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

/** Ses ayarlarının canlı hali: arayüz yazar, ses iş parçacığı okur. */
object AudioBus {
    @Volatile var micGain = 1f
    @Volatile var gameGain = 1f
    /** Mikrofon gürültü engelleme: 0 kapalı, 1 normal, 2 güçlü. */
    @Volatile var noise = 0
    /** Son okumadan beri gönderilen en yüksek seviye (0..32767). */
    @Volatile var micPeak = 0
    @Volatile var gamePeak = 0

    /** Mikrofondan en az bir saniyedir tam sessizlik geliyor: Android sesi başka uygulamaya vermiş demektir. */
    @Volatile var micDead = false

    fun apply(s: Settings) {
        micGain = gain(s.mic, s.micVolume)
        noise = s.noise
        gameGain = gain(s.gameAudio, s.gameVolume)
    }

    fun takeMicPeak(): Int = micPeak.also { micPeak = 0 }
    fun takeGamePeak(): Int = gamePeak.also { gamePeak = 0 }
}

/** Açık/kapalı ve yüzde seviyeden çarpan (0..1). */
fun gain(on: Boolean, volume: Int): Float = if (on) volume.coerceIn(0, 100) / 100f else 0f

/** Tepe değerinden seviye çubuğu sayısı (0..12): -48 dB boş, 0 dB dolu. */
fun levelBars(peak: Int): Int {
    if (peak <= 0) return 0
    val db = 20 * log10(peak / 32768.0)
    return ((db + 48) / 4).roundToInt().coerceIn(0, 12)
}

/**
 * Mikrofon örneklerine (yerinde) oyun sesini katar; taşan değer kırpılır.
 * peaks[0] mikrofonun, peaks[1] oyunun gönderilen tepe değeridir.
 */
internal fun mix(mic: ShortArray, game: ShortArray?, n: Int, micGain: Float, gameGain: Float, peaks: IntArray) {
    var mp = 0; var gp = 0
    for (i in 0 until n) {
        val m = (mic[i] * micGain).toInt()
        val g = if (game != null) (game[i] * gameGain).toInt() else 0
        val am = abs(m); if (am > mp) mp = am
        val ag = abs(g); if (ag > gp) gp = ag
        mic[i] = (m + g).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    peaks[0] = mp.coerceAtMost(Short.MAX_VALUE.toInt()); peaks[1] = gp.coerceAtMost(Short.MAX_VALUE.toInt())
}

/**
 * İki ses saati arasındaki küçük oynamayı yutan tampon.
 * Okuma, içeride [cushion] kadar örnek birikince başlar; veri yetmezse sessizlik verip yeniden biriktirir.
 * [max] dolunca en eski örnekler atılır (gecikme büyümesin).
 */
internal class JitterBuffer(private val cushion: Int, private val max: Int) {
    private val buf = ShortArray(max)
    private var head = 0
    private var size = 0
    private var primed = false

    @Synchronized fun write(src: ShortArray, n: Int) {
        for (i in 0 until n) {
            if (size == max) { head = (head + 1) % max; size-- }
            buf[(head + size) % max] = src[i]; size++
        }
    }

    /** dst'nin ilk n örneğini doldurur. Veri yoksa sıfırla doldurur ve false döner. */
    @Synchronized fun read(dst: ShortArray, n: Int): Boolean {
        if (!primed && size >= maxOf(cushion, n)) primed = true
        if (!primed || size < n) {
            primed = false
            java.util.Arrays.fill(dst, 0, n, 0)
            return false
        }
        for (i in 0 until n) dst[i] = buf[(head + i) % max]
        head = (head + n) % max; size -= n
        return true
    }
}

/**
 * SDP'de Opus'u stereo olarak işaretler (stereo=1; sprop-stereo=1).
 * Teklifte "stereo gönderiyorum", cevapta "stereo kodla" anlamına gelir; Opus yoksa metin değişmez.
 */
fun stereoSdp(sdp: String): String {
    val nl = if ("\r\n" in sdp) "\r\n" else "\n"
    val lines = sdp.split(nl).toMutableList()
    val pts = lines.mapNotNull { Regex("^a=rtpmap:(\\d+) opus/48000", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
    for (pt in pts) {
        val i = lines.indexOfFirst { it.startsWith("a=fmtp:$pt ") }
        if (i >= 0) {
            var l = lines[i]
            if ("sprop-stereo=" !in l) l += ";sprop-stereo=1"
            if (!Regex("[ ;]stereo=").containsMatchIn(l)) l += ";stereo=1"
            lines[i] = l
        } else {
            val at = lines.indexOfFirst { it.startsWith("a=rtpmap:$pt ") }
            lines.add(at + 1, "a=fmtp:$pt stereo=1;sprop-stereo=1")
        }
    }
    return lines.joinToString(nl)
}
