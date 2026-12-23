package com.lexi.akis.stream

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.text.format.DateUtils
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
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
import com.lexi.akis.ui.ShakePanel
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Sallamayı tanır: telefon kısa sürede en az üç kez sertçe yön değiştirmeli.
 * Tek darbe, eğme ve yürüme sayılmaz. [threshold] yerçekimi çıkarılmış ivmedir (m/s²).
 */
internal class ShakeDetector(var threshold: Float) {
    private var gx = 0f; private var gy = 0f; private var gz = 0f
    private var ready = false
    private var lx = 0f; private var ly = 0f; private var lz = 0f
    private var turns = 0
    private var firstAt = 0L
    private var lastAt = 0L
    private var quietUntil = 0L

    /** İvmeölçer örneği ve zamanı (ms). Sallama tamamlanınca bir kez true döner. */
    fun add(x: Float, y: Float, z: Float, now: Long): Boolean {
        if (!ready) { gx = x; gy = y; gz = z; ready = true; return false }
        gx = 0.9f * gx + 0.1f * x; gy = 0.9f * gy + 0.1f * y; gz = 0.9f * gz + 0.1f * z
        val ax = x - gx; val ay = y - gy; val az = z - gz
        if (now < quietUntil) return false
        if (turns > 0 && (now - lastAt > 400 || now - firstAt > 1500)) turns = 0
        if (sqrt(ax * ax + ay * ay + az * az) < threshold) return false
        // İlk sert hareket ya da öncekinin ters yönü: yeni bir gidiş-geliş
        if (turns == 0 || ax * lx + ay * ly + az * lz < 0) {
            if (turns == 0) firstAt = now
            turns++; lastAt = now
            lx = ax; ly = ay; lz = az
        }
        if (turns < 4) return false
        turns = 0; quietUntil = now + 1200 // aynı sallama ikinci kez sayılmasın
        return true
    }

    companion object {
        /** Ayardaki hassasiyet: 0 hafif, 1 normal, 2 sert sallama. */
        fun threshold(level: Int): Float = when (level) { 0 -> 9f; 2 -> 20f; else -> 14f }
    }
}

/** İvmeölçeri dinler, sallanınca [onShake] çağırır (ana iş parçacığı). */
internal class ShakeSensor(ctx: Context, level: Int, private val onShake: () -> Unit) : SensorEventListener {
    private val sm = ctx.getSystemService(SensorManager::class.java)
    private val detector = ShakeDetector(ShakeDetector.threshold(level))

    fun start() { sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) } }
    fun stop() = sm.unregisterListener(this)
    fun level(level: Int) { detector.threshold = ShakeDetector.threshold(level) }

    override fun onSensorChanged(e: SensorEvent) { if (detector.add(e.values[0], e.values[1], e.values[2], e.timestamp / 1_000_000)) onShake() }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

/**
 * Salla kontrolü: ekranda hiçbir şey durmaz; telefon sallanınca altta panel açılır.
 * Kendiliğinden kapanmaz: panelin dışına dokununca ya da yeniden sallayınca kapanır. Akış ekrandayken çalışmaz.
 * "Diğer uygulamaların üzerinde göster" izni ister; ana iş parçacığında kullanılır.
 */
internal class Shake(private val ctx: Context, private val onStop: () -> Unit) : QuickControl, LifecycleOwner, SavedStateRegistryOwner {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val density = ctx.resources.displayMetrics.density
    private var root: FrameLayout? = null
    private var open by mutableStateOf(false)
    /** Panelin açıldığı an: sallarken ekrana değen parmak paneli hemen kapatmasın. */
    private var openedAt = 0L
    private val sensor = ShakeSensor(ctx, Settings.load(ctx).shakeLevel) { set(!open) }
    private val onAppVisible: (Boolean) -> Unit = { visible ->
        if (visible) { sensor.stop(); set(false) } else { sensor.level(Settings.load(ctx).shakeLevel); sensor.start() }
    }
    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = (20 * density).toInt() }

    override fun show() {
        if (root != null) return
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        val view = Root(ctx).apply {
            setViewTreeLifecycleOwner(this@Shake)
            setViewTreeSavedStateRegistryOwner(this@Shake)
            addView(ComposeView(ctx).apply { setContent { AppTheme { this@Shake.ShakeContent() } } })
        }
        view.visibility = View.GONE
        lp.width = panelWidth()
        wm.addView(view, lp)
        root = view
        Live.appVisibleListeners += onAppVisible
        if (!Live.appVisible) sensor.start()
    }

    override fun hide() {
        val view = root ?: return
        root = null
        sensor.stop()
        Live.appVisibleListeners -= onAppVisible
        runCatching { wm.removeView(view) }
        registry.currentState = Lifecycle.State.DESTROYED
    }

    private fun set(value: Boolean) {
        val view = root ?: return
        if (open == value) return
        open = value
        if (value) {
            openedAt = SystemClock.elapsedRealtime()
            lp.width = panelWidth() // ekran dönmüş olabilir
            runCatching { wm.updateViewLayout(view, lp) }
        }
        view.visibility = if (value) View.VISIBLE else View.GONE
        if (value) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun panelWidth(): Int {
        val size = DisplayMetrics()
        @Suppress("DEPRECATION")
        ctx.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(size)
        return min((388 * density).toInt(), size.widthPixels - (24 * density).toInt())
    }

    @Composable
    private fun ShakeContent() {
        if (!open) return
        var micOn by remember { mutableStateOf(Settings.load(ctx).mic) }
        val phase = Live.phase
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(phase) { while (phase is Phase.Live) { now = System.currentTimeMillis(); delay(1000) } }
        val time = (phase as? Phase.Live)?.let { DateUtils.formatElapsedTime(((now - it.since) / 1000).coerceAtLeast(0)) }
        ShakePanel(
            time = time, kbps = Live.kbps, micOn = micOn, scene = Live.scene,
            onMic = { val n = Settings.load(ctx).let { it.copy(mic = !it.mic) }; n.save(ctx); AudioBus.apply(n); micOn = n.mic },
            onScene = { Live.scene = it },
            onStop = { set(false); onStop() },
        )
    }

    /** Panelin dışına, ekranın herhangi bir yerine dokunulunca kapatır; dokunuş oyuna da gider. */
    @SuppressLint("ViewConstructor")
    private inner class Root(ctx: Context) : FrameLayout(ctx) {
        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked != MotionEvent.ACTION_OUTSIDE) return super.dispatchTouchEvent(e)
            if (SystemClock.elapsedRealtime() - openedAt > GRACE_MS) set(false)
            return true
        }
    }

    private companion object { const val GRACE_MS = 500L }
}
