package com.lexi.akis.stream

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.util.Log
import com.lexi.akis.data.Settings
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.CapturerObserver
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoFrame
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Ekranı yakalar ve WebRTC (WHIP) ile sunucuya gönderir. Tek yayın için bir kez kullanılır. */
internal class Engine(
    private val ctx: Context,
    private val s: Settings,
    projection: Intent,
    private val size: Pair<Int, Int>,
    private val events: Events,
) : Preview {
    interface Events {
        fun connected()
        fun failed(message: String)
        /** Kullanıcı ekran paylaşımını sistemden durdurdu. */
        fun projectionStopped()
    }

    private val egl = EglBase.create()
    // Mikrofon verisi sunucuya gitmeden önce onMicBuffer'dan geçer (seviye + oyun sesi)
    private val adm = JavaAudioDeviceModule.builder(ctx)
        .setAudioBufferCallback { buffer, format, channels, rate, bytes, time -> onMicBuffer(buffer, format, channels, rate, bytes); time }
        .setUseStereoInput(s.stereo)
        .apply {
            // Ham mikrofon: görüşme kaynağı yerine düz mikrofon, telefonun yankı/gürültü süzgeçleri kapalı
            // Paylaşım açıksa ses tanıma kaynağı: Android oyunla aynı anda yalnızca buna izin verebilir
            val share = s.micShare && MicShare.allowed(ctx)
            if (s.micRaw || share) {
                setAudioSource(if (share) MediaRecorder.AudioSource.VOICE_RECOGNITION else MediaRecorder.AudioSource.MIC)
                setUseHardwareAcousticEchoCanceler(false)
                setUseHardwareNoiseSuppressor(false)
            }
        }
        .createAudioDeviceModule()
    private val factory: PeerConnectionFactory
    private val helper: SurfaceTextureHelper
    private val capturer: ScreenCapturerAndroid
    private val videoSource: VideoSource
    private val videoTrack: VideoTrack
    private val audioSource: AudioSource
    private val audioTrack: AudioTrack
    private var pc: PeerConnection? = null
    @Volatile private var resource: String? = null
    @Volatile private var stopped = false
    private var lastBytes = 0L
    private var lastAt = 0L
    @Volatile private var game: GameAudio? = null
    // Yalnızca ses iş parçacığı kullanır
    private var micView: ShortBuffer? = null
    private var micViewOf: ByteBuffer? = null
    private var micPcm = ShortArray(0)
    private var gamePcm = ShortArray(0)
    private val peaks = IntArray(2)
    private var denoiser: Denoiser? = null
    private var denoiserKey = 0
    private var zeros = 0L
    // Sahneler: ekran kareleri kapıdan geçer; hazır sahnede yerine sabit görüntü gider
    private val sink: CapturerObserver
    private val frameLock = Any()
    @Volatile private var frameW = size.first
    @Volatile private var frameH = size.second
    private val stillTimer = Executors.newSingleThreadScheduledExecutor()
    // Yalnızca stillTimer kullanır
    private var still: VideoFrame.Buffer? = null
    private var stillKey: Any? = null
    /** Son ekran karesinin anı (nanoTime); 0 ise henüz kare gelmedi. */
    @Volatile private var lastScreenAt = 0L
    private var lastStamp = Long.MIN_VALUE // frameLock altında
    // Önizleme: Stüdyo'nun bağladığı ek çıkışlar
    private val previewSinks = mutableSetOf<org.webrtc.VideoSink>()
    override val eglContext: EglBase.Context get() = egl.eglBaseContext
    override val frameWidth: Int get() = frameW
    override val frameHeight: Int get() = frameH

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx.applicationContext).createInitializationOptions())
        factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true).let {
                if (s.keyframeSec > 0) KeyframeEncoderFactory(it, s.keyframeSec * 1000L) else it
            })
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        helper = SurfaceTextureHelper.create("akis-yakala", egl.eglBaseContext)
        capturer = ScreenCapturerAndroid(projection, object : MediaProjection.Callback() {
            override fun onStop() { if (!stopped) events.projectionStopped() }
        })
        videoSource = factory.createVideoSource(!s.smooth) // ekran paylaşımı sayılırsa zorlanınca kare atlar
        sink = videoSource.capturerObserver
        capturer.initialize(helper, ctx, object : CapturerObserver {
            override fun onCapturerStarted(ok: Boolean) = sink.onCapturerStarted(ok)
            override fun onCapturerStopped() = sink.onCapturerStopped()
            override fun onFrameCaptured(frame: VideoFrame) {
                frameW = frame.buffer.width; frameH = frame.buffer.height
                lastScreenAt = System.nanoTime()
                synchronized(frameLock) { if (Live.scene == Scene.SCREEN && !stopped) send(frame) }
            }
        })
        videoTrack = factory.createVideoTrack("ekran", videoSource)
        AudioBus.apply(s)
        AudioBus.micDead = false
        // Oyun sesi varken yazılımsal gürültü/yankı/seviye işleme kapalı: müziği bozmasın
        val audio = MediaConstraints().apply {
            if (s.gameAudio || s.micRaw) listOf("googEchoCancellation", "googAutoGainControl", "googNoiseSuppression", "googHighpassFilter")
                .forEach { mandatory.add(MediaConstraints.KeyValuePair(it, "false")) }
        }
        audioSource = factory.createAudioSource(audio)
        audioTrack = factory.createAudioTrack("ses", audioSource)
    }

    fun start() {
        capturer.startCapture(size.first, size.second, s.fps)
        startGameAudio()
        stillTimer.scheduleWithFixedDelay({ runCatching { pushStill() }.onFailure { Log.w(TAG, "Sahne gönderilemedi", it) } }, 0, STILL_MS, TimeUnit.MILLISECONDS)
        connect()
    }

    override fun add(sink: org.webrtc.VideoSink) {
        synchronized(previewSinks) { if (!stopped && previewSinks.add(sink)) videoTrack.addSink(sink) }
    }

    override fun remove(sink: org.webrtc.VideoSink) {
        synchronized(previewSinks) { if (previewSinks.remove(sink) && !stopped) runCatching { videoTrack.removeSink(sink) } }
    }

    /** Hazır sahnede sabit görüntüyü (ekranla aynı boyutta), hareketsiz ekranda son kareyi bir kez gönderir. */
    private fun pushStill() {
        val scene = Live.scene
        if (scene == Scene.SCREEN) {
            // Ekranda hareket yoksa Android yeni kare üretmez: son kare yinelenir ki izleyicide donmasın,
            // yeni gelen de görüntüyü hemen alsın
            val last = lastScreenAt
            if (last != 0L && System.nanoTime() - last > (STILL_MS - 20) * 1_000_000) helper.forceFrame()
            return
        }
        val key = Triple(scene, frameW, frameH)
        if (key != stillKey) {
            still?.release()
            val bmp = sceneBitmap(scene, if (scene == Scene.END) s.endText else s.brbText, key.second, key.third)
            still = bmp.toI420(); bmp.recycle(); stillKey = key
        }
        val buffer = still ?: return
        synchronized(frameLock) {
            if (stopped) return
            buffer.retain()
            val frame = VideoFrame(buffer, 0, System.nanoTime())
            send(frame); frame.release()
        }
    }

    /** Kareyi yayına verir. Zamanı ilerlemeyen kare (yinelenen ekran) kodlayıcıda atılacağı için yeniden damgalanır. */
    private fun send(frame: VideoFrame) {
        if (frame.timestampNs > lastStamp) { lastStamp = frame.timestampNs; sink.onFrameCaptured(frame); return }
        lastStamp = maxOf(System.nanoTime(), lastStamp + 1_000_000)
        frame.buffer.retain()
        val again = VideoFrame(frame.buffer, frame.rotation, lastStamp)
        sink.onFrameCaptured(again); again.release()
    }

    /** Yayın sürerken yakalama boyutunu değiştirir (yön değişimi); bağlantı kopmaz. */
    fun resize(w: Int, h: Int) {
        if (stopped) return
        runCatching { capturer.changeCaptureFormat(w, h, s.fps) }.onFailure { Log.w(TAG, "Yön değiştirilemedi", it) }
    }

    /** Oyun sesini yakalamaya başlar (mikrofon izni şart). Başaramazsa yayın mikrofonla sürer. */
    private fun startGameAudio() {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        val projection = capturer.mediaProjection ?: return
        // WebRTC'nin mikrofon için seçtiği hızla aynı
        val rate = ctx.getSystemService(AudioManager::class.java)
            .getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48000
        game = runCatching { GameAudio(projection, rate, if (s.stereo) 2 else 1) }
            .onFailure { Log.w(TAG, "Oyun sesi yakalanamadı", it) }.getOrNull()
    }

    /** Ses iş parçacığı: mikrofon tamponuna seviyeleri uygular ve oyun sesini katar. */
    private fun onMicBuffer(buffer: ByteBuffer, format: Int, channels: Int, rate: Int, bytes: Int) {
        if (format != AudioFormat.ENCODING_PCM_16BIT || bytes <= 0) return
        val view = if (micViewOf === buffer) micView!! else
            buffer.duplicate().order(ByteOrder.nativeOrder()).apply { clear() }.asShortBuffer().also { micView = it; micViewOf = buffer }
        val n = minOf(bytes / 2, view.capacity())
        if (micPcm.size < n) { micPcm = ShortArray(n); gamePcm = ShortArray(n) }
        view.position(0); view.get(micPcm, 0, n)
        // Gerçek mikrofon hiçbir zaman uzun süre tam sıfır vermez; Android susturunca verir
        var silent = true
        for (i in 0 until n) if (micPcm[i].toInt() != 0) { silent = false; break }
        zeros = if (silent) zeros + n else 0
        AudioBus.micDead = zeros >= rate * channels
        // Gürültü engelleme yalnızca mikrofona: oyun sesi henüz katılmadı
        val noise = AudioBus.noise
        if (noise > 0) {
            val key = rate * 10 + channels
            val d = denoiser?.takeIf { denoiserKey == key } ?: Denoiser(rate, channels).also { denoiser = it; denoiserKey = key }
            d.process(micPcm, n, noise)
        } else denoiser = null
        val g = game?.takeIf { it.channels == channels && it.rate == rate }
        g?.read(gamePcm, n)
        mix(micPcm, if (g != null) gamePcm else null, n, AudioBus.micGain, AudioBus.gameGain, peaks)
        view.position(0); view.put(micPcm, 0, n)
        if (peaks[0] > AudioBus.micPeak) AudioBus.micPeak = peaks[0]
        if (peaks[1] > AudioBus.gamePeak) AudioBus.gamePeak = peaks[1]
    }

    /** Yeni bağlantı kurar (ilk bağlantı ve yeniden bağlanma). */
    fun connect() {
        if (stopped) return
        pc?.dispose(); pc = null
        lastBytes = 0; lastAt = 0
        val sent = AtomicBoolean(false)
        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        val conn = factory.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {
                if (state == PeerConnection.IceGatheringState.COMPLETE) sendOffer(sent)
            }
            override fun onConnectionChange(state: PeerConnection.PeerConnectionState) {
                Log.i(TAG, "Bağlantı: $state")
                when (state) {
                    PeerConnection.PeerConnectionState.CONNECTED -> events.connected()
                    PeerConnection.PeerConnectionState.FAILED -> if (!stopped) events.failed("Bağlantı koptu.")
                    else -> {}
                }
            }
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceCandidate(p0: IceCandidate?) {}
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(p0: MediaStream?) {}
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(p0: org.webrtc.DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
        }) ?: return events.failed("Yayın bağlantısı oluşturulamadı.")
        pc = conn

        val sendOnly = RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY)
        val video = conn.addTransceiver(videoTrack, sendOnly)
        val audio = conn.addTransceiver(audioTrack, sendOnly)
        // H264'ü öne al (telefonun donanım kodlayıcısı; sunucularla en uyumlu)
        runCatching {
            val codecs = factory.getRtpSenderCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO).codecs
            video.setCodecPreferences(codecs.sortedBy { if (it.name.equals("H264", true)) 0 else 1 })
        }
        runCatching {
            val p = video.sender.parameters
            p.encodings.firstOrNull()?.apply {
                maxBitrateBps = s.videoKbps * 1000; maxFramerate = s.fps
                // Sabit bit hızı: alt sınır da hedefe çekilir, ağ kötüleşse de düşürülmez
                if (s.cbr) minBitrateBps = s.videoKbps * 1000
            }
            p.degradationPreference = if (s.smooth) org.webrtc.RtpParameters.DegradationPreference.MAINTAIN_FRAMERATE
                else org.webrtc.RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION
            video.sender.parameters = p
        }
        // Hız ölçümü hedefe yakın başlasın: yayının ilk saniyeleri bulanık olmasın
        if (s.smooth) runCatching { conn.setBitrate(null, s.videoKbps * 700, null) }
        if (s.audioKbps > 0) runCatching {
            val p = audio.sender.parameters
            p.encodings.firstOrNull()?.maxBitrateBps = s.audioKbps * 1000
            audio.sender.parameters = p
        }

        conn.createOffer(object : Sdp() {
            override fun onCreateSuccess(d: SessionDescription) {
                conn.setLocalDescription(object : Sdp() {
                    override fun onSetFailure(e: String?) = events.failed("Yayın başlatılamadı: $e")
                }, if (s.stereo) SessionDescription(d.type, stereoSdp(d.description)) else d)
                // Aday toplama uzarsa beklemeden gönder
                Thread { Thread.sleep(3000); sendOffer(sent) }.start()
            }
            override fun onCreateFailure(e: String?) = events.failed("Yayın başlatılamadı: $e")
        }, MediaConstraints())
    }

    private fun sendOffer(sent: AtomicBoolean) {
        val conn = pc ?: return
        if (stopped || !sent.compareAndSet(false, true)) return
        val sdp = conn.localDescription?.description ?: return events.failed("Yayın teklifi oluşturulamadı.")
        Thread {
            try {
                val a = Whip.offer(s.serverUrl.trim(), s.streamKey.trim(), sdp)
                resource = a.resource
                if (stopped) { a.resource?.let { Whip.delete(it, s.streamKey.trim()) }; return@Thread }
                conn.setRemoteDescription(object : Sdp() {
                    override fun onSetFailure(e: String?) = events.failed("Sunucunun cevabı anlaşılamadı.")
                }, SessionDescription(SessionDescription.Type.ANSWER, if (s.stereo) stereoSdp(a.sdp) else a.sdp))
            } catch (e: WhipException) {
                events.failed(e.message ?: "Sunucu yayını kabul etmedi.")
            } catch (e: Exception) {
                Log.w(TAG, "WHIP hatası", e)
                if (!stopped) events.failed("Sunucuya ulaşılamadı. İnternet bağlantını kontrol et.")
            }
        }.start()
    }

    /** Son ölçümden bu yana gönderim hızı ve bağlantının durumu. */
    fun measure(result: (Sample) -> Unit) {
        val conn = pc ?: return
        conn.getStats { report ->
            val bytes = report.statsMap.values.filter { it.type == "outbound-rtp" }
                .sumOf { (it.members["bytesSent"] as? Number)?.toLong() ?: 0L }
            val now = System.nanoTime() / 1_000_000
            val out = report.statsMap.values.firstOrNull { it.type == "outbound-rtp" && it.members["kind"] == "video" }
            val remote = report.statsMap.values.firstOrNull { it.type == "remote-inbound-rtp" && it.members["kind"] == "video" }
            fun num(m: Any?) = (m as? Number)?.toDouble() ?: 0.0
            if (lastAt != 0L && now > lastAt && bytes >= lastBytes) result(Sample(
                kbps = ((bytes - lastBytes) * 8 / (now - lastAt)).toInt(),
                limit = out?.members?.get("qualityLimitationReason") as? String ?: "none",
                sent = num(out?.members?.get("packetsSent")).toLong(), lost = num(remote?.members?.get("packetsLost")).toLong(),
                rttMs = (num(remote?.members?.get("roundTripTime")) * 1000).toInt(), micDead = AudioBus.micDead,
            ))
            lastBytes = bytes; lastAt = now
        }
    }

    fun stop() {
        if (stopped) return
        synchronized(frameLock) { stopped = true }
        synchronized(previewSinks) { previewSinks.forEach { runCatching { videoTrack.removeSink(it) } }; previewSinks.clear() }
        stillTimer.shutdown()
        runCatching { stillTimer.awaitTermination(1, TimeUnit.SECONDS) }
        still?.release(); still = null
        val res = resource; val key = s.streamKey.trim()
        if (res != null) Thread { Whip.delete(res, key) }.start()
        runCatching { game?.stop() }; game = null
        runCatching { capturer.stopCapture() }
        runCatching { pc?.dispose() }; pc = null
        runCatching { capturer.dispose() }
        runCatching { videoTrack.dispose(); videoSource.dispose(); audioTrack.dispose(); audioSource.dispose() }
        runCatching { helper.dispose() }
        runCatching { factory.dispose(); adm.release(); egl.release() }
    }

    private open class Sdp : SdpObserver {
        override fun onCreateSuccess(d: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(e: String?) {}
        override fun onSetFailure(e: String?) {}
    }

    private companion object {
        const val TAG = "Akis"
        /** Sabit sahne ve hareketsiz ekran saniyede 5 kare gider. */
        const val STILL_MS = 200L
    }
}
