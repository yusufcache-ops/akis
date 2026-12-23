package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.lexi.akis.data.Settings
import com.lexi.akis.ui.AppTheme
import com.lexi.akis.ui.CameraRing
import com.lexi.akis.ui.RingPanel
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min

/** Ön kamera deliğinin yeri (px; ekranın o anki yönüne göre). */
data class Hole(val cx: Int, val cy: Int, val r: Int)

/** Panelin kameraya göre açıldığı kenar. */
enum class RingSide { TOP, LEFT, RIGHT }

/**
 * Kamera çentiğinin sınırlarından deliğin kendisini bulur. Sınır çoğu telefonda ekran kenarına kadar uzanır;
 * delik o dikdörtgenin kenardan uzak ucundan [margin] kadar içeridedir (Galaxy S26 Ultra'da ölçüldü: ~5 dp).
 * Yarıçap [minR]..[maxR] arasında tutulur.
 */
fun holeFrom(left: Int, top: Int, right: Int, bottom: Int, screenW: Int, screenH: Int, margin: Int, minR: Int, maxR: Int): Hole {
    val w = right - left; val h = bottom - top
    val half = min(w, h) / 2
    val cx = when { w <= h -> (left + right) / 2; left <= 0 -> maxOf(right - half - margin, half); right >= screenW -> minOf(left + half + margin, screenW - half); else -> (left + right) / 2 }
    val cy = when { h <= w -> (top + bottom) / 2; top <= 0 -> maxOf(bottom - half - margin, half); bottom >= screenH -> minOf(top + half + margin, screenH - half); else -> (top + bottom) / 2 }
    return Hole(cx, cy, half.coerceIn(minR, maxR))
}

/** Elle yapılan ince ayarı ekler. [dx], [dy] telefon dik tutulurkenki yöndedir (px); [rotation] Surface.ROTATION_* değeridir. */
fun Hole.adjusted(dx: Int, dy: Int, dr: Int, rotation: Int): Hole = when (rotation) {
    1 -> Hole(cx + dy, cy - dx, r + dr)
    2 -> Hole(cx - dx, cy - dy, r + dr)
    3 -> Hole(cx - dy, cy + dx, r + dr)
    else -> Hole(cx + dx, cy + dy, r + dr)
}

/** Dikeyde panel üstten, yatayda kameranın bulunduğu yan kenardan açılır. */
fun ringSide(hole: Hole, screenW: Int, screenH: Int): RingSide = when {
    screenH >= screenW || abs(hole.cx - screenW / 2) < screenW / 4 -> RingSide.TOP
    hole.cx < screenW / 2 -> RingSide.LEFT
    else -> RingSide.RIGHT
}

/**
 * Hızlı kontrol halkası: ön kameranın çevresinde ince bir ışık. Dokununca kameradan panel açılır.
 * Akış ekrandayken gizlenir. "Diğer uygulamaların üzerinde göster" izni ister; ana iş parçacığında kullanılır.
 * [preview] ayar içindir: Akış ekrandayken de görünür, dokunmayı almaz.
 */
internal class Ring(private val ctx: Context, private val preview: Boolean = false, private val onStop: () -> Unit) : QuickControl, LifecycleOwner, SavedStateRegistryOwner {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val displays = ctx.getSystemService(DisplayManager::class.java)
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val density = ctx.resources.displayMetrics.density
    private fun px(dp: Float) = (dp * density).toInt()
    private var open by mutableStateOf(false)
    private var hole by mutableStateOf(Hole(0, 0, 0))
    private var side by mutableStateOf(RingSide.TOP)
    private var panelX by mutableIntStateOf(0)
    private var panelW by mutableIntStateOf(0)
    /** Halka her yeniden göründüğünde artar: mikrofon durumu ayarlardan tazelenir. */
    private var shown by mutableIntStateOf(0)
    private var root: Root? = null
    private var fit = Settings.load(ctx)
    private val onAppVisible: (Boolean) -> Unit = { visible ->
        if (visible) toggle(false) else { shown++; refit(Settings.load(ctx)) }
        root?.visibility = if (visible) View.GONE else View.VISIBLE
    }
    // Ekran 180 derece dönünce yapılandırma değişmez ama kamera karşı kenara geçer; bu yüzden ekran dinlenir
    private val onDisplay = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) { if (id == Display.DEFAULT_DISPLAY) update() }
    }
    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        // Kamera deliğinin bulunduğu alana da çizilebilsin
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
        if (preview) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }

    override fun show() {
        if (root != null) return
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        val view = Root(ctx).apply {
            setViewTreeLifecycleOwner(this@Ring)
            setViewTreeSavedStateRegistryOwner(this@Ring)
            addView(ComposeView(ctx).apply { setContent { AppTheme { this@Ring.RingContent() } } })
        }
        place()
        view.visibility = if (Live.appVisible && !preview) View.GONE else View.VISIBLE
        wm.addView(view, lp)
        root = view
        if (!preview) Live.appVisibleListeners += onAppVisible
        displays.registerDisplayListener(onDisplay, Handler(Looper.getMainLooper()))
    }

    override fun hide() {
        val view = root ?: return
        root = null
        displays.unregisterDisplayListener(onDisplay)
        Live.appVisibleListeners -= onAppVisible
        runCatching { wm.removeView(view) }
        registry.currentState = Lifecycle.State.DESTROYED
    }

    /** Halkanın elle yapılan yer ve boyut ayarını uygular. */
    fun refit(s: Settings) { fit = s; update() }

    private fun toggle(value: Boolean) {
        if (open == value) return
        open = value; update()
    }

    private fun update() {
        val before = listOf(lp.gravity, lp.x, lp.y, lp.width, lp.height)
        place()
        // Ekran dinleyicisi parlaklık gibi değişikliklerde de çağrılır: yeri değişmediyse dokunma
        if (before != listOf(lp.gravity, lp.x, lp.y, lp.width, lp.height)) root?.let { runCatching { wm.updateViewLayout(it, lp) } }
    }

    /** Kamerayı bulur; pencereyi kapalıyken deliğin üstüne, açıkken panelin yerine koyar. */
    private fun place() {
        val display = displays.getDisplay(Display.DEFAULT_DISPLAY)
        val size = DisplayMetrics().also { @Suppress("DEPRECATION") display.getRealMetrics(it) }
        val sw = size.widthPixels; val sh = size.heightPixels
        val rect = display.cutout?.boundingRects?.firstOrNull { !it.isEmpty }
        // Kamera deliği yoksa halka üst ortada durur
        hole = (rect?.let { holeFrom(it.left, it.top, it.right, it.bottom, sw, sh, px(5.2f), px(6f), px(16f)) } ?: Hole(sw / 2, px(22f), px(8f)))
            .adjusted(px(fit.ringX / 2f), px(fit.ringY / 2f), px(fit.ringSize / 2f), @Suppress("DEPRECATION") display.rotation)
            .let { it.copy(r = it.r.coerceAtLeast(px(4f))) }
        side = ringSide(hole, sw, sh)
        if (!open) {
            val half = px(TOUCH_DP / 2f)
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = hole.cx - half; lp.y = hole.cy - half
            lp.width = half * 2; lp.height = half * 2
            return
        }
        val edge = px(6f)
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT
        if (side == RingSide.TOP) {
            lp.width = min(px(388f), sw - 2 * edge)
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = (sw - lp.width) / 2; lp.y = edge
        } else {
            // Kameranın yanında yer bırakılır, düğmeler ekranın içine doğru dizilir
            val reach = (if (side == RingSide.LEFT) hole.cx else sw - hole.cx) + hole.r
            lp.width = min(px(366f) + reach, sw - 2 * edge)
            lp.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            lp.x = if (side == RingSide.LEFT) edge else sw - edge - lp.width
            lp.y = hole.cy - sh / 2
        }
        panelX = lp.x; panelW = lp.width
    }

    @Composable
    private fun RingContent() {
        var micOn by remember(shown) { mutableStateOf(Settings.load(ctx).mic) }
        val phase = Live.phase
        val live = phase is Phase.Live || preview
        if (!open) {
            CameraRing(live, micOn || preview, (hole.r / density).dp) { toggle(true) }
            return
        }
        // Saat yalnızca panel açıkken işler: kapalı halka ekranı boşuna yenilemez
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(phase) { while (phase is Phase.Live) { now = System.currentTimeMillis(); delay(1000) } }
        val time = (phase as? Phase.Live)?.let { DateUtils.formatElapsedTime(((now - it.since) / 1000).coerceAtLeast(0)) }
        val edge = 6f
        RingPanel(
            side = side, holeX = (hole.cx - panelX) / density, holeY = hole.cy / density - edge, holeR = hole.r / density, width = panelW / density,
            time = time, kbps = Live.kbps, micOn = micOn, scene = Live.scene,
            onMic = { val n = Settings.load(ctx).let { it.copy(mic = !it.mic) }; n.save(ctx); AudioBus.apply(n); micOn = n.mic },
            onScene = { Live.scene = it },
            onStop = { toggle(false); onStop() },
        )
    }

    /** Panel açıkken dışarı dokunulunca kapatır. */
    @SuppressLint("ViewConstructor")
    private inner class Root(ctx: Context) : FrameLayout(ctx) {
        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) { toggle(false); return true }
            return super.dispatchTouchEvent(e)
        }
    }

    private companion object { const val TOUCH_DP = 52 }
}
