package com.lexi.akis

import com.lexi.akis.data.Quality
import com.lexi.akis.data.Settings
import com.lexi.akis.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.lexi.akis.stream.adjusted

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

    @Test fun sesKarisimi() {
        val peaks = IntArray(2)
        // Seviyeler uygulanır, toplam kırpılır
        val mic = shortArrayOf(1000, -2000, 30000, -30000)
        com.lexi.akis.stream.mix(mic, shortArrayOf(500, 500, 10000, -10000), 4, 0.5f, 1f, peaks)
        assertEquals(listOf<Short>(1000, -500, 25000, -25000), mic.toList())
        assertEquals(15000, peaks[0]); assertEquals(10000, peaks[1])
        val loud = shortArrayOf(30000, -30000)
        com.lexi.akis.stream.mix(loud, shortArrayOf(30000, -30000), 2, 1f, 1f, peaks)
        assertEquals(listOf(Short.MAX_VALUE, Short.MIN_VALUE), loud.toList())
        // Mikrofon kapalı, oyun sesi yok: sessizlik
        val off = shortArrayOf(1234, -1234)
        com.lexi.akis.stream.mix(off, null, 2, com.lexi.akis.stream.gain(false, 100), 1f, peaks)
        assertEquals(listOf<Short>(0, 0), off.toList()); assertEquals(0, peaks[0])
        assertEquals(0.65f, com.lexi.akis.stream.gain(true, 65), 0.0001f)
        // Seviye çubuğu: sessiz 0, tam seviye 12, -24 dB yarısı
        assertEquals(0, com.lexi.akis.stream.levelBars(0)); assertEquals(12, com.lexi.akis.stream.levelBars(32767))
        assertEquals(6, com.lexi.akis.stream.levelBars(2068))
    }

    @Test fun sahneRenkDonusumu() {
        // 4x2: beyaz, siyah, kırmızı, mavi sütunları (BT.601 sınırlı aralık)
        val row = intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        val y = ByteArray(8); val u = ByteArray(2); val v = ByteArray(2)
        com.lexi.akis.stream.argbToI420(row + row, 4, 2, y, u, v)
        assertEquals(listOf(235, 16, 82, 41), y.take(4).map { it.toInt() and 255 })
        assertEquals(y.take(4), y.drop(4))
        // Renk düzlemi 2x2 ortalama: (beyaz+siyah) gri, (kırmızı+mavi) mor
        assertEquals(128, u[0].toInt() and 255); assertEquals(128, v[0].toInt() and 255)
        assertEquals(165, u[1].toInt() and 255); assertEquals(175, v[1].toInt() and 255)
    }

    @Test fun yayinAyarlari() {
        // Elle bit hızı otomatiğin yerine geçer ve sınırlanır
        assertEquals(2500, Settings().videoKbps)
        assertEquals(6000, Settings(videoKbpsCustom = 6000).videoKbps)
        assertEquals(Settings.MIN_KBPS, Settings(videoKbpsCustom = 5).videoKbps)
        assertEquals(Settings.MAX_KBPS, Settings(videoKbpsCustom = 99999).videoKbps)
        // Anahtar kare saati: ilk kare, aralık dolunca ve kodlayıcı zorlayınca
        val k = com.lexi.akis.stream.KeyframeClock(2000)
        assertTrue(k.due(10_000)); assertFalse(k.due(11_000)); assertFalse(k.due(11_999)); assertTrue(k.due(12_000))
        assertTrue(k.due(12_500, forced = true)); assertFalse(k.due(14_000)); assertTrue(k.due(14_500))
    }

    @Test fun katmanlar() {
        // Adres: boş kapalı, şemasız https, http/https dışı ve boşluklu reddedilir
        assertNull(com.lexi.akis.stream.layerUrl("  "))
        assertEquals("https://eggarcade.org/sohbet?k=1", com.lexi.akis.stream.layerUrl(" eggarcade.org/sohbet?k=1 "))
        assertEquals("http://a.b/c", com.lexi.akis.stream.layerUrl("http://a.b/c"))
        assertNull(com.lexi.akis.stream.layerUrl("file:///sdcard/x.html")); assertNull(com.lexi.akis.stream.layerUrl("a b.com"))
        // Yer: ekranın içinde kalır; sohbet solda altta, uyarılar ortada üstte; ikisi çakışmaz
        for ((w, h) in listOf(1080 to 2340, 2340 to 1080)) {
            val chat = com.lexi.akis.stream.layerBounds(com.lexi.akis.stream.LayerKind.CHAT, w, h)
            val alerts = com.lexi.akis.stream.layerBounds(com.lexi.akis.stream.LayerKind.ALERTS, w, h)
            for (b in listOf(chat, alerts)) assertTrue(b.x >= 0 && b.y >= 0 && b.x + b.w <= w && b.y + b.h <= h && b.w > 0 && b.h > 0)
            assertEquals(0, chat.x); assertTrue(chat.y > h / 3)
            assertEquals((w - alerts.w) / 2, alerts.x); assertTrue(alerts.y + alerts.h <= chat.y)
        }
        assertTrue(Settings(bubble = false, alertUrl = "x.y").needsOverlay); assertFalse(Settings(bubble = false).needsOverlay)
    }

    @Test fun stereoSdp() {
        val f: (String) -> String = { com.lexi.akis.stream.stereoSdp(it) }
        val base = "v=0\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111 0\r\na=rtpmap:111 opus/48000/2\r\na=fmtp:111 minptime=10;useinbandfec=1\r\na=rtpmap:0 PCMU/8000\r\n"
        val out = f(base)
        assertTrue("a=fmtp:111 minptime=10;useinbandfec=1;sprop-stereo=1;stereo=1\r\n" in out)
        assertTrue("a=rtpmap:0 PCMU/8000\r\n" in out)
        // İkinci kez uygulanınca değişmez; fmtp yoksa eklenir; Opus yoksa dokunulmaz
        assertEquals(out, f(out))
        assertEquals("a=rtpmap:96 opus/48000/2\na=fmtp:96 stereo=1;sprop-stereo=1\na=mid:0", f("a=rtpmap:96 opus/48000/2\na=mid:0"))
        assertEquals("m=video 9\r\na=rtpmap:102 H264/90000", f("m=video 9\r\na=rtpmap:102 H264/90000"))
    }

    @Test fun gurultuEngelleme() {
        val rate = 48000; val n = rate * 8; val lag = com.lexi.akis.stream.Denoiser.SIZE
        val rnd = java.util.Random(1)
        // Trafo uğultusu: 100 Hz ve katları + hafif hışırtı
        val hum = DoubleArray(n) { i -> (1..10).sumOf { h -> 1500.0 / h * Math.sin(2 * Math.PI * 100 * h * i / rate + h) } + rnd.nextGaussian() * 60 }
        // Konuşma benzeri: perdesi oynayan harmonikler, 0,35 sn hece, 0,2 sn ara
        var ph = 0.0
        val voice = DoubleArray(n) { i ->
            val t = i.toDouble() / rate; ph += 2 * Math.PI * (150 + 25 * Math.sin(2 * Math.PI * 0.9 * t)) / rate
            val u = t % 0.55; val env = if (u < 0.35) Math.pow(Math.sin(Math.PI * u / 0.35), 2.0) else 0.0
            env * (1..20).sumOf { h -> 5000.0 / h * Math.sin(h * ph) }
        }
        fun run(x: DoubleArray, level: Int): ShortArray {
            val pcm = ShortArray(n) { x[it].toInt().coerceIn(-32768, 32767).toShort() }
            val d = com.lexi.akis.stream.Denoiser(rate, 1); val b = ShortArray(480); var i = 0
            while (i < n) { System.arraycopy(pcm, i, b, 0, 480); d.process(b, 480, level); System.arraycopy(b, 0, pcm, i, 480); i += 480 }
            return pcm
        }
        val from = rate * 3
        fun db(a: Double, b: Double) = 10 * Math.log10(a / b)
        fun snr(out: ShortArray, delay: Int): Double {
            var s = 0.0; var e = 0.0
            for (i in from until n) { val v = voice[i - delay]; s += v * v; e += (out[i] - v) * (out[i] - v) }
            return db(s, e)
        }
        val mixed = DoubleArray(n) { hum[it] + voice[it] }
        val before = snr(ShortArray(n) { mixed[it].toInt().coerceIn(-32768, 32767).toShort() }, 0)
        for (level in 1..2) {
            val quiet = run(hum, level)
            val cut = db((from until n).sumOf { hum[it] * hum[it] }, (from until n).sumOf { quiet[it].toDouble() * quiet[it] })
            val clean = snr(run(voice, level), lag); val after = snr(run(mixed, level), lag)
            println("GURULTU seviye=$level ugultu=-%.1f dB, temiz ses SNR=%.1f dB, karisik SNR %.1f -> %.1f dB".format(cut, clean, before, after))
            assertTrue("uğultu $cut", cut > 17); assertTrue("temiz $clean", clean > 20); assertTrue("karışık $before $after", after > before + 5)
        }
        // Stereo: kanallar karışmaz
        val st = ShortArray(9600) { if (it % 2 == 0) (3000 * Math.sin(it * 0.05)).toInt().toShort() else 0 }
        com.lexi.akis.stream.Denoiser(rate, 2).process(st, st.size, 1)
        assertTrue((1 until st.size step 2).all { st[it].toInt() == 0 })
        // Hız: 8 sn ses gerçek zamandan çok daha kısa sürede işlenmeli
        val t0 = System.nanoTime(); run(mixed, 2); println("GURULTU sure=${(System.nanoTime() - t0) / 1_000_000} ms / 8000 ms ses")
    }

    @Test fun sesTesti() {
        val t = com.lexi.akis.stream.SoundTest; val rate = com.lexi.akis.stream.SoundTest.RATE
        // 10 sn: baştan sona uğultu, 3. saniyeden sonra yarım saniyelik sesler
        val pcm = ShortArray(rate * 10) { i ->
            val hum = 1000 * Math.sin(2 * Math.PI * 100 * i / rate)
            val talk = if (i > rate * 3 && (i / (rate / 2)) % 2 == 0) 8000 * Math.sin(2 * Math.PI * (400 + 100 * Math.sin(i / 9000.0)) * i / rate) else 0.0
            (hum + talk).toInt().toShort()
        }
        val copy = pcm.copyOf()
        assertEquals(-33, t.ambientDb(pcm, 1)) // 1000 tepe = -33,3 dBFS: konuşma ölçüme karışmaz
        val clean = t.process(pcm, 1, 1, 1f)
        assertTrue("kayıt değişmemeli", pcm.contentEquals(copy))
        val after = t.ambientDb(clean, 1)
        assertTrue("ortam $after", after <= -50)
        // Kapalıyken ses aynen kalır, seviye uygulanır
        assertTrue(t.process(pcm, 1, 0, 1f).contentEquals(pcm))
        assertEquals(pcm[rate * 4 + 77] / 2, t.process(pcm, 1, 0, 0.5f)[rate * 4 + 77].toInt())
        assertEquals(-96, t.ambientDb(ShortArray(rate * 10), 1)); assertEquals(-96, t.ambientDb(ShortArray(10), 1))
    }

    @Test fun kameraHalkasi() {
        fun hole(l: Int, t: Int, r: Int, b: Int, w: Int, h: Int) = com.lexi.akis.stream.holeFrom(l, t, r, b, w, h, 0, 10, 60)
        // Dikey: sınır üst kenara uzanır, delik alt ucundadır
        assertEquals(com.lexi.akis.stream.Hole(540, 60, 40), hole(500, 0, 580, 100, 1080, 2340))
        // Yatay: aynı delik solda ve sağda
        assertEquals(com.lexi.akis.stream.Hole(60, 540, 40), hole(0, 500, 100, 580, 2340, 1080))
        assertEquals(com.lexi.akis.stream.Hole(2280, 540, 40), hole(2240, 500, 2340, 580, 2340, 1080))
        // Kenara uzanmayan kare sınır; aşırı küçük ve büyük yarıçaplar sınırlanır
        assertEquals(com.lexi.akis.stream.Hole(540, 60, 30), hole(510, 30, 570, 90, 1080, 2340))
        assertEquals(10, hole(535, 30, 545, 40, 1080, 2340).r); assertEquals(60, hole(240, 0, 840, 200, 1080, 2340).r)
        // S26 Ultra fotoğrafından ölçülen: sınır 0..104, delik merkezi 59, yarıçap 30 (yatay sol ve sağ)
        val s26 = com.lexi.akis.stream.holeFrom(0, 510, 104, 570, 2340, 1080, 14, 10, 60)
        assertEquals(com.lexi.akis.stream.Hole(60, 540, 30), s26)
        assertEquals(com.lexi.akis.stream.Hole(2280, 540, 30), com.lexi.akis.stream.holeFrom(2236, 510, 2340, 570, 2340, 1080, 14, 10, 60))
        assertEquals(com.lexi.akis.stream.Hole(540, 60, 30), com.lexi.akis.stream.holeFrom(510, 0, 570, 104, 1080, 2340, 14, 10, 60))
        // İnce ayar telefonla birlikte döner: dikte aşağı (dy) = solda sağa, sağda sola
        fun turned(rotation: Int) = com.lexi.akis.stream.Hole(100, 100, 30).adjusted(3, 5, 2, rotation).let { listOf(it.cx, it.cy, it.r) }
        assertEquals(listOf(103, 105, 32), turned(0)); assertEquals(listOf(105, 97, 32), turned(1))
        assertEquals(listOf(97, 95, 32), turned(2)); assertEquals(listOf(95, 103, 32), turned(3))
        val side = { x: Int, w: Int, h: Int -> com.lexi.akis.stream.ringSide(com.lexi.akis.stream.Hole(x, 60, 40), w, h) }
        assertEquals(com.lexi.akis.stream.RingSide.TOP, side(540, 1080, 2340)); assertEquals(com.lexi.akis.stream.RingSide.TOP, side(100, 1080, 2340))
        assertEquals(com.lexi.akis.stream.RingSide.LEFT, side(60, 2340, 1080)); assertEquals(com.lexi.akis.stream.RingSide.RIGHT, side(2280, 2340, 1080))
        assertEquals(com.lexi.akis.stream.RingSide.TOP, side(1170, 2340, 1080)) // deliksiz telefon, yatay
    }

    @Test fun sallama() {
        // 50 Hz ivmeölçer; telefon yatık durur, yerçekimi z'de. move(t sn) -> yatay ivme
        fun shakes(level: Int, seconds: Int = 4, move: (Double) -> Double): Int {
            val d = com.lexi.akis.stream.ShakeDetector(com.lexi.akis.stream.ShakeDetector.threshold(level))
            return (0 until seconds * 50).count { i -> val t = i / 50.0; d.add(move(t).toFloat(), 0f, 9.81f, 5000L + i * 20) }
        }
        val shake = { peak: Double -> { t: Double -> if (t in 1.0..2.0) peak * Math.sin(2 * Math.PI * 4 * t) else 0.0 } }
        assertEquals(1, shakes(1, move = shake(25.0))) // bir sallama tek kez sayılır
        assertEquals(0, shakes(1, move = shake(11.0))); assertEquals(1, shakes(0, move = shake(14.0)))
        assertEquals(0, shakes(2, move = shake(18.0))); assertEquals(1, shakes(2, move = shake(32.0)))
        // Sayılmayanlar: tek darbe, yavaş eğme, yürüme
        assertEquals(0, shakes(0) { t -> if (t in 1.0..1.06) 40.0 else 0.0 })
        assertEquals(0, shakes(0) { t -> 9.0 * Math.sin(2 * Math.PI * 0.3 * t) })
        assertEquals(0, shakes(0, 10) { t -> 4.0 * Math.sin(2 * Math.PI * 2 * t) })
        // İki ayrı sallama iki kez sayılır (aç, kapat)
        assertEquals(2, shakes(1, 6) { t -> if (t in 1.0..1.8 || t in 4.0..4.8) 25 * Math.sin(2 * Math.PI * 4 * t) else 0.0 })
    }

    @Test fun yayinYonu() {
        val o = com.lexi.akis.data.Orientation.entries
        fun p(i: Int, w: Int, h: Int) = com.lexi.akis.stream.isPortrait(o[i], w, h)
        assertTrue(p(0, 1080, 2340)); assertFalse(p(0, 2340, 1080)) // otomatik ekranı izler
        assertTrue(p(1, 2340, 1080)); assertFalse(p(2, 1080, 2340)) // elle seçim sabittir
        // Dönünce boyut yalnızca yer değiştirir
        assertEquals(720 to 1560, com.lexi.akis.stream.captureSize(2340, 1080, 720, p(0, 1080, 2340)))
        assertEquals(1560 to 720, com.lexi.akis.stream.captureSize(2340, 1080, 720, p(0, 2340, 1080)))
    }

    @Test fun yayinSagligi() {
        fun run(n: Int, limit: (Int) -> String = { "none" }, lost: (Int) -> Long = { 0 }) =
            (1..n).fold(com.lexi.akis.stream.Health()) { h, i -> h.add(com.lexi.akis.stream.Sample(2000, limit(i), i * 100L, lost(i), 40)) }
        assertTrue(run(5).verdict().startsWith("Ölçülüyor"))
        assertTrue(run(100).verdict().startsWith("Telefonundan sorunsuz"))
        assertTrue(run(100, { if (it % 5 == 0) "bandwidth" else "none" }).let { it.network == 20 && it.verdict().startsWith("Yükleme") })
        assertTrue(run(100, { if (it % 5 == 0) "cpu" else "none" }).verdict().startsWith("Telefon zorlanıyor"))
        val loss = run(100, lost = { it * 5L }); assertEquals(5.0, loss.lossPercent, 0.01); assertTrue(loss.verdict().contains("paket kaybı"))
        // Yeniden bağlanınca sayaçlar sıfırlansa da toplam korunur
        val again = loss.dropped().add(com.lexi.akis.stream.Sample(2000, "none", 50, 1, 0))
        assertEquals(10_050L, again.sent); assertEquals(501L, again.lost); assertEquals(40, again.rttMs)
        assertTrue(again.verdict().startsWith("Bağlantı 1 kez"))
        assertEquals(1, again.add(com.lexi.akis.stream.Sample(2000, "none", 60, 1, 0, micDead = true)).micDead); assertEquals(0, again.micDead)
    }

    @Test fun sesTamponu() {
        val j = com.lexi.akis.stream.JitterBuffer(cushion = 4, max = 8)
        val out = ShortArray(2)
        // Yastık dolmadan okuma sessizlik verir
        j.write(shortArrayOf(1, 2), 2)
        assertFalse(j.read(out, 2)); assertEquals(listOf<Short>(0, 0), out.toList())
        j.write(shortArrayOf(3, 4), 2)
        assertTrue(j.read(out, 2)); assertEquals(listOf<Short>(1, 2), out.toList())
        assertTrue(j.read(out, 2)); assertEquals(listOf<Short>(3, 4), out.toList())
        // Veri bitince sessizlik, sonra yeniden yastık beklenir
        assertFalse(j.read(out, 2))
        j.write(shortArrayOf(5, 6), 2); assertFalse(j.read(out, 2))
        // Taşınca en eski örnekler atılır
        j.write(ShortArray(10) { (10 + it).toShort() }, 10)
        assertTrue(j.read(out, 2)); assertEquals(listOf<Short>(12, 13), out.toList())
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
