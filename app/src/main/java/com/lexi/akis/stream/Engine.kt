package com.lexi.akis.stream

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.util.Log
import com.lexi.akis.data.Settings
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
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
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.atomic.AtomicBoolean

/** Ekranı yakalar ve WebRTC (WHIP) ile sunucuya gönderir. Tek yayın için bir kez kullanılır. */
internal class Engine(
    private val ctx: Context,
    private val s: Settings,
    projection: Intent,
    private val size: Pair<Int, Int>,
    private val events: Events,
) {
    interface Events {
        fun connected()
        fun failed(message: String)
        /** Kullanıcı ekran paylaşımını sistemden durdurdu. */
        fun projectionStopped()
    }

    private val egl = EglBase.create()
    private val adm = JavaAudioDeviceModule.builder(ctx).createAudioDeviceModule()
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

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx.applicationContext).createInitializationOptions())
        factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        helper = SurfaceTextureHelper.create("akis-yakala", egl.eglBaseContext)
        capturer = ScreenCapturerAndroid(projection, object : MediaProjection.Callback() {
            override fun onStop() { if (!stopped) events.projectionStopped() }
        })
        videoSource = factory.createVideoSource(true) // ekran paylaşımı
        capturer.initialize(helper, ctx, videoSource.capturerObserver)
        videoTrack = factory.createVideoTrack("ekran", videoSource)
        audioSource = factory.createAudioSource(MediaConstraints())
        audioTrack = factory.createAudioTrack("ses", audioSource)
        audioTrack.setEnabled(s.mic)
    }

    fun start() {
        capturer.startCapture(size.first, size.second, s.fps)
        connect()
    }

    fun setMicEnabled(on: Boolean) = audioTrack.setEnabled(on)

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
        conn.addTransceiver(audioTrack, sendOnly)
        // H264'ü öne al (telefonun donanım kodlayıcısı; sunucularla en uyumlu)
        runCatching {
            val codecs = factory.getRtpSenderCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO).codecs
            video.setCodecPreferences(codecs.sortedBy { if (it.name.equals("H264", true)) 0 else 1 })
        }
        runCatching {
            val p = video.sender.parameters
            p.encodings.firstOrNull()?.apply { maxBitrateBps = s.videoKbps * 1000; maxFramerate = s.fps }
            video.sender.parameters = p
        }

        conn.createOffer(object : Sdp() {
            override fun onCreateSuccess(d: SessionDescription) {
                conn.setLocalDescription(object : Sdp() {
                    override fun onSetFailure(e: String?) = events.failed("Yayın başlatılamadı: $e")
                }, d)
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
                }, SessionDescription(SessionDescription.Type.ANSWER, a.sdp))
            } catch (e: WhipException) {
                events.failed(e.message ?: "Sunucu yayını kabul etmedi.")
            } catch (e: Exception) {
                Log.w(TAG, "WHIP hatası", e)
                if (!stopped) events.failed("Sunucuya ulaşılamadı. İnternet bağlantını kontrol et.")
            }
        }.start()
    }

    /** Son ölçümden bu yana gönderim hızı (kbps). */
    fun measure(result: (Int) -> Unit) {
        val conn = pc ?: return
        conn.getStats { report ->
            val bytes = report.statsMap.values.filter { it.type == "outbound-rtp" }
                .sumOf { (it.members["bytesSent"] as? Number)?.toLong() ?: 0L }
            val now = System.nanoTime() / 1_000_000
            if (lastAt != 0L && now > lastAt && bytes >= lastBytes) result(((bytes - lastBytes) * 8 / (now - lastAt)).toInt())
            lastBytes = bytes; lastAt = now
        }
    }

    fun stop() {
        if (stopped) return
        stopped = true
        val res = resource; val key = s.streamKey.trim()
        if (res != null) Thread { Whip.delete(res, key) }.start()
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

    private companion object { const val TAG = "Akis" }
}
