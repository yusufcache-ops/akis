package com.lexi.akis.stream

/** Bir saniyelik gönderim ölçümü. Sayaçlar bağlantının başından beridir; [limit] kodlayıcıyı o an kısan neden. */
data class Sample(val kbps: Int, val limit: String, val sent: Long, val lost: Long, val rttMs: Int, val micDead: Boolean = false)

/** Yayının özeti: takılmanın nereden geldiğini söyler. Değişmez; her ölçümde yenisi üretilir. */
data class Health(
    val seconds: Int = 0, val network: Int = 0, val phone: Int = 0, val drops: Int = 0,
    val sent: Long = 0, val lost: Long = 0, val rttMs: Int = 0,
    /** Mikrofonun başka uygulamada olduğu saniyeler. */
    val micDead: Int = 0,
    private val lastSent: Long = 0, private val lastLost: Long = 0,
) {
    fun add(s: Sample): Health {
        // Yeniden bağlanınca sayaçlar sıfırdan başlar
        val fresh = s.sent < lastSent
        return copy(
            seconds = seconds + 1,
            network = network + if (s.limit == "bandwidth") 1 else 0,
            micDead = micDead + if (s.micDead) 1 else 0,
            phone = phone + if (s.limit == "cpu") 1 else 0,
            sent = sent + if (fresh) s.sent else s.sent - lastSent,
            lost = lost + (if (fresh) s.lost else s.lost - lastLost).coerceAtLeast(0),
            rttMs = if (s.rttMs > 0) s.rttMs else rttMs, lastSent = s.sent, lastLost = s.lost,
        )
    }

    fun dropped() = copy(drops = drops + 1)

    /** Kayıp paketlerin yüzdesi. */
    val lossPercent: Double get() = if (sent > 0) lost * 100.0 / sent else 0.0

    /** Tek cümlelik sonuç: en belirgin neden. İlk saniyeler (hız ölçülürken) sayılmasın diye 20 sn beklenir. */
    fun verdict(): String = when {
        seconds < 20 -> "Ölçülüyor…"
        drops > 0 -> "Bağlantı $drops kez koptu. İnternetin kesiliyor."
        phone * 100 > seconds * 5 && phone >= network -> "Telefon zorlanıyor. 720p ve 30 fps dene."
        network * 100 > seconds * 5 -> "Yükleme hızın yetmiyor. Bit hızını düşür."
        lossPercent > 2 -> "İnternetinde paket kaybı var. Modeme yaklaş ya da ağ değiştir."
        else -> "Telefonundan sorunsuz çıkıyor. Takılma sunucuda ya da izleyicinin internetinde."
    }
}
