package com.lexi.akis

import com.lexi.akis.data.Quality
import com.lexi.akis.data.Settings
import com.lexi.akis.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AkisTest {
    private fun release(tag: String, apk: Boolean = true, draft: Boolean = false) = """
        {"tag_name":"$tag","name":"Akış 0.1.7","body":"- Yeni ayarlar\n- Düzeltmeler","draft":$draft,"prerelease":false,
         "assets":[${if (apk) """{"name":"akis-7.apk","browser_download_url":"https://github.com/x/akis-7.apk","size":1234}""" else ""}]}
    """.trimIndent()

    @Test fun yeniSurumBulunur() {
        val i = Updater.parseRelease(release("build-7"), installedCode = 5)!!
        assertEquals(7, i.code); assertEquals("0.1.7", i.name); assertEquals(1234L, i.size)
        assertTrue(i.notes.startsWith("- Yeni ayarlar"))
    }

    @Test fun eskiVeyaEksikSurumAtlanir() {
        assertNull(Updater.parseRelease(release("build-7"), installedCode = 7))
        assertNull(Updater.parseRelease(release("build-9", apk = false), installedCode = 1))
        assertNull(Updater.parseRelease(release("build-9", draft = true), installedCode = 1))
        assertNull(Updater.parseRelease(release("v1.0"), installedCode = 1))
    }

    @Test fun bitHiziVeHazirlik() {
        assertEquals(2500, Settings.recommendedKbps(Quality.P720, 30))
        assertEquals(6750, Settings.recommendedKbps(Quality.P1080, 60))
        assertFalse(Settings().ready)
        assertTrue(Settings(streamKey = "abc").ready)
    }

    @Test fun whipAdresleri() {
        val base = "https://yayin.eggarcade.org/w"
        assertEquals("https://yayin.eggarcade.org/w/oturum/42", com.lexi.akis.stream.Whip.resolve(base, "/w/oturum/42"))
        assertEquals("https://baska.org/x", com.lexi.akis.stream.Whip.resolve(base, "https://baska.org/x"))
        assertNull(com.lexi.akis.stream.Whip.resolve(base, null))
        assertTrue(com.lexi.akis.stream.Whip.errorText(401).contains("anahtar"))
    }

    @Test fun yakalamaBoyutu() {
        // 1440x3120 ekran, 720p dikey: kısa kenar 720, oran korunur, çift sayı
        assertEquals(720 to 1560, com.lexi.akis.stream.captureSize(1440, 3120, 720, portrait = true))
        assertEquals(1560 to 720, com.lexi.akis.stream.captureSize(3120, 1440, 720, portrait = false))
        val (w, h) = com.lexi.akis.stream.captureSize(1080, 2340, 480, portrait = true)
        assertTrue(w % 2 == 0 && h % 2 == 0 && w == 480)
    }

    /** Sahte WHIP sunucusu: doğru anahtarla 201 + cevap + Location, yanlış anahtarla 401. */
    @Test fun whipIstegi() {
        val server = java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        var body = ""; var type = ""
        val t = Thread {
            repeat(2) {
                server.accept().use { sock ->
                    val input = sock.getInputStream().bufferedReader()
                    val headers = generateSequence { input.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    val len = headers.first { it.startsWith("Content-Length", true) }.substringAfter(":").trim().toInt()
                    val buf = CharArray(len); var n = 0; while (n < len) n += input.read(buf, n, len - n)
                    val ok = headers[0].startsWith("POST /w") && headers.any { it.equals("Authorization: Bearer gizli", true) }
                    if (ok) { body = String(buf); type = headers.first { it.startsWith("Content-Type", true) }.substringAfter(":").trim() }
                    val out = sock.getOutputStream()
                    if (ok) out.write("HTTP/1.1 201 Created\r\nLocation: /w/oturum/7\r\nContent-Length: 9\r\nConnection: close\r\n\r\nv=0 cevap".toByteArray())
                    else out.write("HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    out.flush()
                }
            }
        }.apply { start() }
        try {
            val url = "http://127.0.0.1:${server.localPort}/w"
            val a = com.lexi.akis.stream.Whip.offer(url, "gizli", "v=0 teklif")
            assertEquals("v=0 cevap", a.sdp); assertEquals("$url/oturum/7", a.resource)
            assertEquals("v=0 teklif", body); assertEquals("application/sdp", type)
            val err = runCatching { com.lexi.akis.stream.Whip.offer(url, "yanlis", "v=0") }.exceptionOrNull()
            assertTrue(err is com.lexi.akis.stream.WhipException && err.message!!.contains("anahtar"))
        } finally { t.join(3000); server.close() }
    }
}
