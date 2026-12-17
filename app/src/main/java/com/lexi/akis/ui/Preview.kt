package com.lexi.akis.ui

import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.lexi.akis.stream.Preview
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Sunucuya giden görüntünün canlı önizlemesi (saniyede en çok 15 kare çizer). */
@Composable
fun StreamPreview(preview: Preview, modifier: Modifier = Modifier) {
    key(preview) {
        val renderer = remember {
            EglRenderer("akis-onizleme").also { r ->
                runCatching {
                    r.init(preview.eglContext, EglBase.CONFIG_PLAIN, GlRectDrawer())
                    r.setFpsReduction(15f)
                    r.setLayoutAspectRatio(preview.frameWidth.toFloat() / preview.frameHeight)
                }
            }
        }
        DisposableEffect(Unit) {
            preview.add(renderer)
            onDispose { preview.remove(renderer); runCatching { renderer.release() } }
        }
        AndroidView(modifier = modifier, factory = { context ->
            val view = TextureView(context)
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) { runCatching { renderer.createEglSurface(surface) } }
                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, w: Int, h: Int) {}
                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                    // Yüzey bırakılmadan önce çizim bitsin
                    val done = CountDownLatch(1)
                    runCatching { renderer.releaseEglSurface { done.countDown() } }.onFailure { done.countDown() }
                    done.await(500, TimeUnit.MILLISECONDS)
                    return true
                }
            }
            view
        })
    }
}
