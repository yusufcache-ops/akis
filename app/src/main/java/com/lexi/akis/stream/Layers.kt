package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.input.InputManager
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient

/** Katmanın ekrandaki yeri (px, sol üst köşeye göre). */
data class LayerBounds(val x: Int, val y: Int, val w: Int, val h: Int)

enum class LayerKind { CHAT, ALERTS }

/** Sohbet sol altta, uyarılar üst ortada; dikey ve yatay ekrana göre oranlanır. */
fun layerBounds(kind: LayerKind, screenW: Int, screenH: Int): LayerBounds {
    val portrait = screenH >= screenW
    return when (kind) {
        LayerKind.CHAT -> {
            val w = (screenW * if (portrait) 0.62f else 0.32f).toInt()
            val h = (screenH * if (portrait) 0.30f else 0.55f).toInt()
            LayerBounds(0, screenH - h - (screenH * if (portrait) 0.08f else 0f).toInt(), w, h)
        }
        LayerKind.ALERTS -> {
            val w = (screenW * if (portrait) 0.90f else 0.50f).toInt()
            val h = (screenH * if (portrait) 0.22f else 0.35f).toInt()
            LayerBounds((screenW - w) / 2, (screenH * if (portrait) 0.08f else 0f).toInt(), w, h)
        }
    }
}

/** Ayara yazılan adresi yüklenebilir hale getirir: boşsa null, şema yoksa https eklenir, http/https dışı reddedilir. */
fun layerUrl(text: String): String? {
    val t = text.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() }) return null
    val url = if ("://" in t) t else "https://$t"
    return url.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }
}

/**
 * Yayın katmanları: sohbet ve uyarı sayfaları oyunun üstünde saydam web pencereleri olarak durur;
 * ekran yakalandığı için yayına da girer. Dokunmalar alttaki oyuna geçer.
 * "Diğer uygulamaların üzerinde göster" izni ister; ana iş parçacığında kullanılır.
 */
internal class Layers(private val ctx: Context, chatUrl: String, alertUrl: String) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val wanted = listOfNotNull(layerUrl(chatUrl)?.let { LayerKind.CHAT to it }, layerUrl(alertUrl)?.let { LayerKind.ALERTS to it })
    private val shown = mutableListOf<Triple<LayerKind, WebView, WindowManager.LayoutParams>>()
    private val onAppVisible: (Boolean) -> Unit = { visible -> shown.forEach { it.second.visibility = if (visible) View.GONE else View.VISIBLE } }

    val empty: Boolean get() = wanted.isEmpty()

    @SuppressLint("SetJavaScriptEnabled")
    fun show() {
        if (shown.isNotEmpty()) return
        // Android 12+: üstteki pencere bu saydamlıktan opaksa alttaki uygulamaya dokunmalar engellenir
        val alpha = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch else 1f
        val (sw, sh) = screen()
        for ((kind, url) in wanted) runCatching {
            val web = WebView(ctx).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false // uyarı sesleri kendiliğinden çalsın
                webViewClient = WebViewClient() // bağlantılar tarayıcıya gitmesin
                visibility = if (Live.appVisible) View.GONE else View.VISIBLE
                loadUrl(url)
            }
            val b = layerBounds(kind, sw, sh)
            val lp = WindowManager.LayoutParams(
                b.w, b.h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START; x = b.x; y = b.y; this.alpha = alpha }
            wm.addView(web, lp)
            shown += Triple(kind, web, lp)
        }.onFailure { Log.w(TAG, "Katman açılamadı: $kind", it) }
        Live.appVisibleListeners += onAppVisible
    }

    /** Ekran döndüğünde katmanları yeni boyuta göre yerleştirir. */
    fun place() {
        val (sw, sh) = screen()
        shown.forEach { (kind, web, lp) ->
            val b = layerBounds(kind, sw, sh)
            lp.x = b.x; lp.y = b.y; lp.width = b.w; lp.height = b.h
            runCatching { wm.updateViewLayout(web, lp) }
        }
    }

    fun hide() {
        Live.appVisibleListeners -= onAppVisible
        shown.forEach { (_, web, _) -> runCatching { wm.removeView(web) }; runCatching { web.destroy() } }
        shown.clear()
    }

    private fun screen(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        else ctx.resources.displayMetrics.let { it.widthPixels to it.heightPixels }

    private companion object { const val TAG = "Akis" }
}
