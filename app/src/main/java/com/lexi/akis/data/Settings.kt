package com.lexi.akis.data

import android.content.Context

/** Yayının yönü: otomatikte telefonun o anki yönünü izler. */
enum class Orientation(val label: String) { AUTO("Otomatik"), PORTRAIT("Dikey"), LANDSCAPE("Yatay") }

/** Yayındaki hızlı kontrolün görünümü. */
enum class Control { SHAKE, RING, BUBBLE }

/** Yayın kalitesi (dikey yayında kısa kenar). */
enum class Quality(val label: String, val height: Int) { P480("480p", 480), P720("720p", 720), P1080("1080p", 1080) }

/** Tüm ayarlar; telefonda saklanır. */
data class Settings(
    val serverUrl: String = DEFAULT_SERVER,
    val streamKey: String = "",
    val quality: Quality = Quality.P720,
    val fps: Int = 30,
    val orientation: Orientation = Orientation.AUTO,
    /** Ağ ya da telefon yetişmeyince: true çözünürlük düşer akıcı kalır, false net kalır kare atlar. */
    val smooth: Boolean = true,
    val gameAudio: Boolean = true,
    val mic: Boolean = true,
    val gameVolume: Int = 100,
    val micVolume: Int = 100,
    val bubble: Boolean = true,
    val control: Control = Control.SHAKE,
    /** Sallama hassasiyeti: 0 hafif, 1 normal, 2 sert. */
    val shakeLevel: Int = 1,
    /** Halkanın elle ince ayarı (yarım dp adım; telefon dik tutulurken sağa, aşağı, büyük artı). */
    val ringX: Int = 0,
    val ringY: Int = 0,
    val ringSize: Int = 0,
    val reconnect: Boolean = true,
    val brbText: String = "Birazdan döneceğim",
    val endText: String = "Yayın bitti, izlediğin için teşekkürler",
    /** Elle girilen görüntü bit hızı (kbps); 0 ise kaliteye göre otomatik. */
    val videoKbpsCustom: Int = 0,
    /** Sabit bit hızı: en düşük bit hızı da hedefe çekilir. */
    val cbr: Boolean = false,
    /** Anahtar kare aralığı (sn); 0 ise kodlayıcının kendi ayarı. */
    val keyframeSec: Int = 0,
    /** Ses bit hızı (kbps); 0 ise otomatik. */
    val audioKbps: Int = 0,
    /** Ham mikrofon: telefonun ve WebRTC'nin ses işlemesi (yankı, gürültü) kapalı. */
    val micRaw: Boolean = false,
    /** Oyun mikrofonu kullanırken paylaşmayı dene (erişilebilirlik izni ister). */
    val micShare: Boolean = false,
    /** Mikrofonda sabit gürültü (uğultu, fan) engelleme: 0 kapalı, 1 normal, 2 güçlü. */
    val noise: Int = 1,
    /** Ses iki kanal (stereo) gider; kapalıysa tek kanal. */
    val stereo: Boolean = false,
    /** Yayında oyunun üstünde gösterilecek sohbet ve uyarı sayfaları; boşsa kapalı. */
    val chatUrl: String = "",
    val alertUrl: String = "",
) {
    /** Yayına başlamak için sunucu ve anahtar dolu olmalı. */
    val ready: Boolean get() = serverUrl.isNotBlank() && streamKey.isNotBlank()

    /** Balon ya da katmanlar için "üstte gösterme" izni gerekiyor mu. */
    val needsOverlay: Boolean get() = bubble || chatUrl.isNotBlank() || alertUrl.isNotBlank()

    /** Kaliteye ve kare hızına göre önerilen görüntü bit hızı (kbps). */
    val videoKbps: Int get() = if (videoKbpsCustom > 0) videoKbpsCustom.coerceIn(MIN_KBPS, MAX_KBPS) else recommendedKbps(quality, fps)

    fun save(ctx: Context) {
        prefs(ctx).edit()
            .putString("sunucu", serverUrl).putString("anahtar", streamKey)
            .putString("kalite", quality.name).putInt("fps", fps).putString("yon", orientation.name).putBoolean("akici", smooth)
            .putBoolean("oyun_sesi", gameAudio).putBoolean("mikrofon", mic)
            .putInt("oyun_seviye", gameVolume).putInt("mikrofon_seviye", micVolume)
            .putBoolean("balon", bubble).putString("kontrol", control.name).putInt("sallama", shakeLevel)
            .putInt("halka_x", ringX).putInt("halka_y", ringY).putInt("halka_boyut", ringSize).putBoolean("yeniden_baglan", reconnect)
            .putString("ara_yazi", brbText).putString("kapanis_yazi", endText)
            .putInt("bit_hizi", videoKbpsCustom).putBoolean("cbr", cbr)
            .putInt("anahtar_kare", keyframeSec).putInt("ses_bit_hizi", audioKbps)
            .putBoolean("mikrofon_ham", micRaw).putBoolean("mikrofon_paylas", micShare).putBoolean("stereo", stereo).putInt("gurultu", noise).putString("sohbet_adres", chatUrl).putString("uyari_adres", alertUrl)
            .apply()
    }

    companion object {
        const val DEFAULT_SERVER = "https://yayin.eggarcade.org/w"
        val FPS = listOf(30, 60)
        /** Halka ince ayarının sınırı (yarım dp adım): 20 dp. */
        const val RING_MAX = 40
        const val MIN_KBPS = 300
        const val MAX_KBPS = 20000
        val KEYFRAME_SEC = listOf(0, 1, 2, 4)
        /** Opus'un desteklediği en yüksek ses bit hızı (RFC 6716). */
        const val MAX_AUDIO_KBPS = 510
        /** Ses bit hızı sürgüsünün adımı; sürgünün en solu (0) otomatiktir. */
        const val AUDIO_STEP = 10

        fun recommendedKbps(q: Quality, fps: Int): Int {
            val base = when (q) { Quality.P480 -> 1500; Quality.P720 -> 2500; Quality.P1080 -> 4500 }
            return if (fps >= 60) base * 3 / 2 else base
        }

        fun load(ctx: Context): Settings {
            val p = prefs(ctx); val d = Settings()
            return Settings(
                serverUrl = p.getString("sunucu", d.serverUrl) ?: d.serverUrl,
                streamKey = p.getString("anahtar", "") ?: "",
                quality = runCatching { Quality.valueOf(p.getString("kalite", d.quality.name)!!) }.getOrDefault(d.quality),
                fps = p.getInt("fps", d.fps).takeIf { it in FPS } ?: d.fps,
                orientation = runCatching { Orientation.valueOf(p.getString("yon", d.orientation.name)!!) }.getOrDefault(d.orientation),
                gameAudio = p.getBoolean("oyun_sesi", d.gameAudio),
                mic = p.getBoolean("mikrofon", d.mic),
                gameVolume = p.getInt("oyun_seviye", d.gameVolume).coerceIn(0, 100),
                micVolume = p.getInt("mikrofon_seviye", d.micVolume).coerceIn(0, 100),
                bubble = p.getBoolean("balon", d.bubble),
                control = runCatching { Control.valueOf(p.getString("kontrol", d.control.name)!!) }.getOrDefault(d.control),
                shakeLevel = p.getInt("sallama", d.shakeLevel).coerceIn(0, 2),
                ringX = p.getInt("halka_x", 0).coerceIn(-RING_MAX, RING_MAX),
                ringY = p.getInt("halka_y", 0).coerceIn(-RING_MAX, RING_MAX),
                ringSize = p.getInt("halka_boyut", 0).coerceIn(-RING_MAX, RING_MAX),
                reconnect = p.getBoolean("yeniden_baglan", d.reconnect),
                brbText = p.getString("ara_yazi", d.brbText) ?: d.brbText,
                endText = p.getString("kapanis_yazi", d.endText) ?: d.endText,
                smooth = p.getBoolean("akici", d.smooth),
                videoKbpsCustom = p.getInt("bit_hizi", 0).coerceIn(0, MAX_KBPS),
                cbr = p.getBoolean("cbr", d.cbr),
                keyframeSec = p.getInt("anahtar_kare", 0).takeIf { it in KEYFRAME_SEC } ?: 0,
                audioKbps = p.getInt("ses_bit_hizi", 0).coerceIn(0, MAX_AUDIO_KBPS),
                micRaw = p.getBoolean("mikrofon_ham", d.micRaw),
                micShare = p.getBoolean("mikrofon_paylas", d.micShare),
                stereo = p.getBoolean("stereo", d.stereo),
                noise = p.getInt("gurultu", d.noise).coerceIn(0, 2),
                chatUrl = p.getString("sohbet_adres", "") ?: "",
                alertUrl = p.getString("uyari_adres", "") ?: "",
            )
        }

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)
    }
}
