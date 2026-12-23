package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.text.format.DateUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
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
import com.lexi.akis.ui.BubbleButton
import com.lexi.akis.ui.BubbleMenu
import com.lexi.akis.ui.Lg
import kotlinx.coroutines.delay
import kotlin.math.hypot

/** Yayın sürerken oyunun üstünde duran hızlı kontrol: sallayınca açılan panel ([Shake]), kamera halkası ([Ring]) ya da balon ([Bubble]). */
internal interface QuickControl {
    fun show()
    fun hide()
}

/**
 * Hızlı kontrol balonu: yayın sürerken diğer uygulamaların üstünde durur.
 * Sürüklenince en yakın kenara yapışır; dokununca menü açılır. Akış ekrandayken gizlenir.
 * "Diğer uygulamaların üzerinde göster" izni ister; ana iş parçacığında kullanılır.
 */
internal class Bubble(private val ctx: Context, private val onStop: () -> Unit) : QuickControl, LifecycleOwner, SavedStateRegistryOwner {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val density = ctx.resources.displayMetrics.density
    private var open by mutableStateOf(false)
    private var onRight by mutableStateOf(true)
    /** Menü açıkken balonun pencere içindeki üst boşluğu (px): balon yerinden oynamasın. */
    private var pad by mutableIntStateOf(0)
    /** Balon her yeniden göründüğünde artar: mikrofon durumu ayarlardan tazelenir. */
    private var shown by mutableIntStateOf(0)
    /** Balonun ekrandaki üst konumu (px). */
    private var topY = (ctx.resources.displayMetrics.heightPixels * 0.35f).toInt()
    private var root: Root? = null
    private val onAppVisible: (Boolean) -> Unit = { visible ->
        if (visible) toggle(false) else shown++
        root?.visibility = if (visible) View.GONE else View.VISIBLE
    }
    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    )

    override fun show() {
        if (root != null) return
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        val view = Root(ctx).apply {
            setViewTreeLifecycleOwner(this@Bubble)
            setViewTreeSavedStateRegistryOwner(this@Bubble)
            // Dikkat: burada adı "Content" olan bir işlev ComposeView'in kendi Content()'ine gider ve sonsuz döngüye girer
            addView(ComposeView(ctx).apply { setContent { AppTheme { this@Bubble.BubbleContent() } } })
        }
        place()
        // Akış ekrandayken pencere tümüyle gizlenir (boş, sıfır boyutlu pencere bırakılmaz)
        view.visibility = if (Live.appVisible) View.GONE else View.VISIBLE
        wm.addView(view, lp)
        root = view
        Live.appVisibleListeners += onAppVisible
    }

    override fun hide() {
        val view = root ?: return
        root = null
        Live.appVisibleListeners -= onAppVisible
        runCatching { wm.removeView(view) }
        registry.currentState = Lifecycle.State.DESTROYED
    }

    private fun toggle(value: Boolean) {
        if (open == value) return
        open = value; place()
        root?.let { wm.updateViewLayout(it, lp) }
    }

    /** Pencereyi kenara yaslar; menü açıkken tasarımdaki gibi balonun 54 dp üstünden başlar. */
    private fun place() {
        lp.gravity = Gravity.TOP or (if (onRight) Gravity.END else Gravity.START)
        lp.x = 0
        lp.y = if (open) (topY - (54 * density).toInt()).coerceAtLeast(0) else topY
        pad = topY - lp.y
    }

    @Composable
    private fun BubbleContent() {
        val c = Lg.c
        var micOn by remember(shown) { mutableStateOf(Settings.load(ctx).mic) }
        val phase = Live.phase
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(phase) { while (phase is Phase.Live) { now = System.currentTimeMillis(); delay(1000) } }
        val live = phase is Phase.Live
        val time = (phase as? Phase.Live)?.let { DateUtils.formatElapsedTime(((now - it.since) / 1000).coerceAtLeast(0)) } ?: "00:00"
        val dot = if (live) c.danger else c.warning
        val topPad = with(LocalDensity.current) { pad.toDp() }
        // Kenar boşluğu gölgeye yer bırakır; menü balonun ekran içi tarafında açılır
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val button = @Composable { BubbleButton(time, dot, open, { toggle(!open) }, Modifier.padding(top = topPad)) }
            if (!onRight) button()
            if (open) BubbleMenu(
                status = if (live) "Canlı" else "Bağlanıyor…", statusColor = if (live) c.dangerText else c.warningText, dot = dot,
                info = if (live) "$time · ${Live.kbps} kbps" else "", micOn = micOn, scene = Live.scene,
                onMic = { val n = Settings.load(ctx).let { it.copy(mic = !it.mic) }; n.save(ctx); AudioBus.apply(n); micOn = n.mic },
                onScene = { Live.scene = it },
                onStop = { toggle(false); onStop() },
            )
            if (onRight) button()
        }
    }

    /** Sürüklemeyi ekran koordinatlarıyla izler; menü açıkken dışarı dokunulunca kapatır. */
    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class Root(ctx: Context) : FrameLayout(ctx) {
        private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        private var downX = 0f; private var downY = 0f
        private var startX = 0; private var startY = 0
        private var dragging = false

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) { toggle(false); return true }
            return super.dispatchTouchEvent(e)
        }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; dragging = false }
                MotionEvent.ACTION_MOVE -> if (!open && !dragging && hypot(e.rawX - downX, e.rawY - downY) > slop) {
                    dragging = true
                    // Sürüklerken sol üst köşeye göre mutlak konum
                    val at = IntArray(2); getLocationOnScreen(at)
                    startX = at[0]; startY = lp.y
                    lp.gravity = Gravity.TOP or Gravity.START; lp.x = startX
                    wm.updateViewLayout(this, lp)
                }
            }
            return dragging
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (!dragging) return super.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (e.rawX - downX).toInt()
                    lp.y = (startY + (e.rawY - downY).toInt()).coerceAtLeast(0)
                    wm.updateViewLayout(this, lp)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    onRight = lp.x + width / 2 > resources.displayMetrics.widthPixels / 2
                    topY = lp.y
                    place(); wm.updateViewLayout(this, lp)
                }
            }
            return true
        }
    }
}
