package com.lexi.akis.stream

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** WHIP: WebRTC teklifini (SDP) sunucuya gönderir, cevabı alır. Anahtar Bearer olarak gider. */
object Whip {
    class Answer(val sdp: String, val resource: String?)

    /** Location başlığı göreli olabilir; yayın adresine göre tam adrese çevirir. */
    fun resolve(base: String, location: String?): String? =
        location?.takeIf { it.isNotBlank() }?.let { runCatching { URI(base).resolve(it.trim()).toString() }.getOrNull() }

    /** Kullanıcıya gösterilecek anlaşılır hata. */
    fun errorText(code: Int): String = when (code) {
        401, 403 -> "Yayın anahtarı kabul edilmedi. Ayarlardan anahtarı kontrol et."
        404 -> "Sunucu adresi bulunamadı. Ayarlardan adresi kontrol et."
        409 -> "Bu anahtarla zaten bir yayın açık."
        in 500..599 -> "Sunucu şu an cevap vermiyor ($code)."
        else -> "Sunucu yayını kabul etmedi ($code)."
    }

    fun offer(url: String, key: String, sdp: String): Answer {
        var target = url
        repeat(3) {
            val c = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; instanceFollowRedirects = false
                connectTimeout = 10_000; readTimeout = 15_000
                setRequestProperty("Content-Type", "application/sdp")
                setRequestProperty("Accept", "application/sdp")
                if (key.isNotBlank()) setRequestProperty("Authorization", "Bearer $key")
            }
            c.outputStream.use { it.write(sdp.toByteArray()) }
            val code = c.responseCode
            if (code in listOf(301, 302, 307, 308)) {
                target = resolve(target, c.getHeaderField("Location")) ?: throw WhipException(errorText(code)); return@repeat
            }
            if (code !in 200..299) throw WhipException(errorText(code))
            return Answer(c.inputStream.bufferedReader().readText(), resolve(target, c.getHeaderField("Location")))
        }
        throw WhipException("Sunucu sürekli yönlendiriyor.")
    }

    /** Yayını sunucuda kapatır (hata önemsiz). */
    fun delete(resource: String, key: String) {
        runCatching {
            (URL(resource).openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"; connectTimeout = 5_000; readTimeout = 5_000
                if (key.isNotBlank()) setRequestProperty("Authorization", "Bearer $key")
            }.responseCode
        }
    }
}

class WhipException(message: String) : Exception(message)

/** Yayın dikey mi: otomatikte ekranın o anki yönü, değilse seçilen yön. */
fun isPortrait(orientation: com.lexi.akis.data.Orientation, screenW: Int, screenH: Int): Boolean = when (orientation) {
    com.lexi.akis.data.Orientation.AUTO -> screenH >= screenW
    com.lexi.akis.data.Orientation.PORTRAIT -> true
    com.lexi.akis.data.Orientation.LANDSCAPE -> false
}

/** Yakalama boyutu: kısa kenar kaliteye, oran ekrana göre; çift sayıya yuvarlanır. */
fun captureSize(screenW: Int, screenH: Int, shortSide: Int, portrait: Boolean): Pair<Int, Int> {
    val s = minOf(screenW, screenH).coerceAtLeast(1); val l = maxOf(screenW, screenH)
    val short = shortSide / 2 * 2
    val long = (l.toLong() * short / s).toInt() / 2 * 2
    return if (portrait) short to long else long to short
}
