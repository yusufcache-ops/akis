package com.lexi.akis.data

import android.content.Context

/** Yayın kalitesi (dikey yayında kısa kenar). */
enum class Quality(val label: String, val height: Int) { P480("480p", 480), P720("720p", 720), P1080("1080p", 1080) }

/** Tüm ayarlar; telefonda saklanır. */
data class Settings(
    val serverUrl: String = DEFAULT_SERVER,
    val streamKey: String = "",
    val quality: Quality = Quality.P720,
    val fps: Int = 30,
    val portrait: Boolean = true,
    val gameAudio: Boolean = true,
    val mic: Boolean = true,
    val gameVolume: Int = 100,
    val micVolume: Int = 100,
    val bubble: Boolean = true,
    val reconnect: Boolean = true,
    val brbText: String = "Birazdan döneceğim",
    val endText: String = "Yayın bitti, izlediğin için teşekkürler",
) {
    /** Yayına başlamak için sunucu ve anahtar dolu olmalı. */
    val ready: Boolean get() = serverUrl.isNotBlank() && streamKey.isNotBlank()

    /** Kaliteye ve kare hızına göre önerilen görüntü bit hızı (kbps). */
    val videoKbps: Int get() = recommendedKbps(quality, fps)

    fun save(ctx: Context) {
        prefs(ctx).edit()
            .putString("sunucu", serverUrl).putString("anahtar", streamKey)
            .putString("kalite", quality.name).putInt("fps", fps).putBoolean("dikey", portrait)
            .putBoolean("oyun_sesi", gameAudio).putBoolean("mikrofon", mic)
            .putInt("oyun_seviye", gameVolume).putInt("mikrofon_seviye", micVolume)
            .putBoolean("balon", bubble).putBoolean("yeniden_baglan", reconnect)
            .putString("ara_yazi", brbText).putString("kapanis_yazi", endText)
            .apply()
    }

    companion object {
        const val DEFAULT_SERVER = "https://yayin.eggarcade.org/w"
        val FPS = listOf(30, 60)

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
                portrait = p.getBoolean("dikey", d.portrait),
                gameAudio = p.getBoolean("oyun_sesi", d.gameAudio),
                mic = p.getBoolean("mikrofon", d.mic),
                gameVolume = p.getInt("oyun_seviye", d.gameVolume).coerceIn(0, 100),
                micVolume = p.getInt("mikrofon_seviye", d.micVolume).coerceIn(0, 100),
                bubble = p.getBoolean("balon", d.bubble),
                reconnect = p.getBoolean("yeniden_baglan", d.reconnect),
                brbText = p.getString("ara_yazi", d.brbText) ?: d.brbText,
                endText = p.getString("kapanis_yazi", d.endText) ?: d.endText,
            )
        }

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)
    }
}
