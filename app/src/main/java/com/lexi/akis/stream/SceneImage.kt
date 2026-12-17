package com.lexi.akis.stream

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.PathParser
import org.webrtc.JavaI420Buffer

/** Hazır sahnenin görüntüsünü çizer: tasarımdaki zemin, simge ve ortada [text]. */
internal fun sceneBitmap(scene: Scene, text: String, w: Int, h: Int): Bitmap {
    val end = scene == Scene.END
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val (top, bottom) = if (end) 0xFF0E1A33.toInt() to 0xFF1E3566.toInt() else 0xFFEAF1FF.toInt() to 0xFFE3F7F8.toInt()
    p.shader = LinearGradient(0f, 0f, w * 0.36f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
    cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    p.shader = null

    val unit = minOf(w, h) / 100f
    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (end) 0xFFE6EDFF.toInt() else 0xFF0E1A33.toInt()
        textSize = 6.5f * unit
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, (w * 0.8f).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).build()
    val icon = 20f * unit; val gap = 6f * unit
    val y0 = (h - (icon + gap + layout.height)) / 2f

    // Simge: 24'lük çizim alanı, çizgi 1.8 (uygulamadaki simgelerle aynı)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f
    p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
    p.color = if (end) 0xFF9CC0FF.toInt() else 0xFF2F6BF0.toInt()
    cv.save(); cv.translate((w - icon) / 2f, y0); cv.scale(icon / 24f, icon / 24f)
    (if (end) END_ICON else BRB_ICON).forEach { cv.drawPath(PathParser.createPathFromPathData(it), p) }
    cv.restore()

    cv.save(); cv.translate(w * 0.1f, y0 + icon + gap); layout.draw(cv); cv.restore()
    return bmp
}

internal val BRB_ICON = listOf("M4 9h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5V9z", "M17 11h1.5a2.5 2.5 0 0 1 0 5H17M8 3v2M12 3v2")
internal val END_ICON = listOf("M5 21V4M5 4h11l-2 4 2 4H5")

/** Görüntüyü WebRTC'nin beklediği I420 tampona çevirir. Tampon çağırana aittir (release edilmeli). */
internal fun Bitmap.toI420(): JavaI420Buffer {
    val w = width; val h = height; val cw = (w + 1) / 2; val ch = (h + 1) / 2
    val px = IntArray(w * h); getPixels(px, 0, w, 0, 0, w, h)
    val y = ByteArray(w * h); val u = ByteArray(cw * ch); val v = ByteArray(cw * ch)
    argbToI420(px, w, h, y, u, v)
    val buf = JavaI420Buffer.allocate(w, h)
    val dy = buf.dataY; val du = buf.dataU; val dv = buf.dataV
    for (r in 0 until h) { dy.position(r * buf.strideY); dy.put(y, r * w, w) }
    for (r in 0 until ch) {
        du.position(r * buf.strideU); du.put(u, r * cw, cw)
        dv.position(r * buf.strideV); dv.put(v, r * cw, cw)
    }
    return buf
}

/** ARGB pikselleri I420'ye çevirir (BT.601, sınırlı aralık). Renk düzlemleri 2x2 ortalamayla küçülür. */
internal fun argbToI420(px: IntArray, w: Int, h: Int, y: ByteArray, u: ByteArray, v: ByteArray) {
    val cw = (w + 1) / 2
    for (j in 0 until h) for (i in 0 until w) {
        val c = px[j * w + i]; val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
        y[j * w + i] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
    }
    for (j in 0 until h step 2) for (i in 0 until w step 2) {
        var r = 0; var g = 0; var b = 0; var n = 0
        for (dj in 0..1) for (di in 0..1) {
            val x = i + di; val yy = j + dj
            if (x < w && yy < h) { val c = px[yy * w + x]; r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255; n++ }
        }
        r /= n; g /= n; b /= n
        val k = (j / 2) * cw + i / 2
        u[k] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte()
        v[k] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte()
    }
}
