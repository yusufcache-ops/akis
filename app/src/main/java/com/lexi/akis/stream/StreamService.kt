package com.lexi.akis.stream

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import com.lexi.akis.MainActivity
import com.lexi.akis.R
import com.lexi.akis.data.Settings

/** Yayını uygulama arka plandayken de sürdüren servis. */
class StreamService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var engine: Engine? = null
    private var bubble: QuickControl? = null
    private var layers: Layers? = null
    private var settings = Settings()
    private var tries = 0

    // Otomatik yön: telefon dönünce yayın da döner. Kısa bekleme, dönüş sırasındaki ara halleri yok sayar.
    private val displays by lazy { getSystemService(android.hardware.display.DisplayManager::class.java) }
    private val turn = Runnable {
        val (sw, sh) = screenSize()
        val size = captureSize(sw, sh, settings.quality.height, screenPortrait())
        if (engine != null && size != Live.frameSize) { engine?.resize(size.first, size.second); Live.frameSize = size }
    }
    private val onDisplay = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayRemoved(id: Int) {}
        override fun onDisplayChanged(id: Int) {
            if (id == android.view.Display.DEFAULT_DISPLAY) { main.removeCallbacks(turn); main.postDelayed(turn, 300) }
        }
    }

    private fun screenPortrait(): Boolean {
        val m = android.util.DisplayMetrics()
        @Suppress("DEPRECATION") displays.getDisplay(android.view.Display.DEFAULT_DISPLAY).getRealMetrics(m)
        return isPortrait(settings.orientation, m.widthPixels, m.heightPixels)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        layers?.place()
    }

    override fun onCreate() {
        super.onCreate()
        com.lexi.akis.data.CrashLog.install(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { finish(Phase.Idle); return START_NOT_STICKY }
            ACTION_START -> {
                val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                                    else @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_DATA)
                if (data == null || engine != null) return START_NOT_STICKY
                begin(data)
            }
        }
        return START_NOT_STICKY
    }

    private fun begin(projection: Intent) {
        settings = Settings.load(this)
        tries = 0
        Live.kbps = 0
        Live.health = null
        Live.phase = Phase.Connecting
        // Önce ön plana geç: Android ekran yakalamaya ancak bundan sonra izin verir
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (mic && Build.VERSION.SDK_INT >= 30) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        try {
            startForeground(NOTIFICATION_ID, notification("Bağlanıyor…"), type)
            val (sw, sh) = screenSize()
            val size = captureSize(sw, sh, settings.quality.height, screenPortrait())
            Live.frameSize = size
            engine = Engine(this, settings, projection, size, object : Engine.Events {
                override fun connected() = main.post { onConnected() }.let {}
                override fun failed(message: String) = main.post { onFailed(message) }.let {}
                override fun projectionStopped() = main.post { finish(Phase.Idle) }.let {}
            }).also { it.start(); Live.preview = it }
            if (settings.orientation == com.lexi.akis.data.Orientation.AUTO) displays.registerDisplayListener(onDisplay, main)
            if (android.provider.Settings.canDrawOverlays(this))
                layers = runCatching { Layers(this, settings.chatUrl, settings.alertUrl).takeIf { !it.empty }?.also { it.show() } }
                    .onFailure { Log.w(TAG, "Katmanlar gösterilemedi", it) }.getOrNull()
            // Katmanlardan sonra eklenir: üstlerinde kalsın
            if (settings.bubble && android.provider.Settings.canDrawOverlays(this)) {
                val stop = { finish(Phase.Idle) }
                bubble = runCatching { when (settings.control) {
                    com.lexi.akis.data.Control.SHAKE -> Shake(this, stop)
                    com.lexi.akis.data.Control.RING -> Ring(this, onStop = stop)
                    com.lexi.akis.data.Control.BUBBLE -> Bubble(this, stop)
                }.also { it.show() } }
                    .onFailure { Log.w(TAG, "Hızlı kontrol gösterilemedi", it) }.getOrNull()
            }
            main.postDelayed(ticker, 1000)
        } catch (e: Exception) {
            Log.e(TAG, "Yayın başlatılamadı", e)
            finish(Phase.Error("Yayın başlatılamadı: ${e.message ?: e.javaClass.simpleName}"))
        }
    }

    private fun onConnected() {
        if (engine == null) return
        tries = 0
        if (Live.phase !is Phase.Live) Live.phase = Phase.Live(System.currentTimeMillis())
        notify("Canlı yayındasın")
    }

    private fun onFailed(message: String) {
        val e = engine ?: return
        val wasLive = Live.phase is Phase.Live
        // Yalnızca canlıyken kopan bağlantı yeniden denenir; anahtar / adres hatası hemen gösterilir
        if (wasLive && settings.reconnect && tries < MAX_TRIES) {
            tries++
            Live.health = Live.health?.dropped()
            Live.phase = Phase.Connecting
            notify("Bağlantı koptu, yeniden bağlanıyor ($tries/$MAX_TRIES)…")
            main.postDelayed({ if (engine === e) e.connect() }, 2000L * tries)
        } else if (Live.phase is Phase.Connecting && tries in 1 until MAX_TRIES && settings.reconnect) {
            tries++
            notify("Yeniden bağlanıyor ($tries/$MAX_TRIES)…")
            main.postDelayed({ if (engine === e) e.connect() }, 2000L * tries)
        } else finish(Phase.Error(message))
    }

    private val ticker = object : Runnable {
        override fun run() {
            val e = engine ?: return
            if (Live.phase is Phase.Live) e.measure { m -> main.post { if (engine === e) { Live.kbps = m.kbps; Live.health = (Live.health ?: Health()).add(m) } } }
            main.postDelayed(this, 1000)
        }
    }

    private fun finish(end: Phase) {
        main.removeCallbacksAndMessages(null)
        val e = engine; engine = null
        displays.unregisterDisplayListener(onDisplay); main.removeCallbacks(turn)
        bubble?.hide(); bubble = null
        layers?.hide(); layers = null
        Live.preview = null
        Live.phase = end
        Live.kbps = 0
        Live.scene = Scene.SCREEN
        if (e != null) Thread { e.stop() }.start()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        displays.unregisterDisplayListener(onDisplay); main.removeCallbacks(turn)
        bubble?.hide(); bubble = null
        layers?.hide(); layers = null
        Live.preview = null
        engine?.let { e -> engine = null; Thread { e.stop() }.start() }
        if (Live.busy) Live.phase = Phase.Idle
        super.onDestroy()
    }

    private fun screenSize(): Pair<Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        else android.util.DisplayMetrics().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
    }

    private fun notify(text: String) = getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))

    private fun notification(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Yayın", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, StreamService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_akis)
            .setContentTitle("Akış")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Yayını durdur", stop).build())
            .build()
    }

    companion object {
        private const val TAG = "Akis"
        private const val CHANNEL = "yayin"
        private const val NOTIFICATION_ID = 1
        private const val MAX_TRIES = 5
        private const val ACTION_START = "com.lexi.akis.BASLAT"
        private const val ACTION_STOP = "com.lexi.akis.DURDUR"
        private const val EXTRA_DATA = "izin"

        /** Ekran yakalama izni alındıktan sonra çağrılır. */
        fun start(ctx: Context, projection: Intent) {
            ctx.startForegroundService(Intent(ctx, StreamService::class.java).setAction(ACTION_START).putExtra(EXTRA_DATA, projection))
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, StreamService::class.java).setAction(ACTION_STOP))
        }
    }
}
