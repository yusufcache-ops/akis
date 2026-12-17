package com.lexi.akis.stream

import android.os.SystemClock
import org.webrtc.EncodedImage
import org.webrtc.VideoCodecInfo
import org.webrtc.VideoCodecStatus
import org.webrtc.VideoEncoder
import org.webrtc.VideoEncoderFactory
import org.webrtc.VideoFrame
import org.webrtc.WrappedNativeVideoEncoder

/** Anahtar kare zamanı: son anahtar kareden beri [intervalMs] geçtiyse sıradaki kare anahtar olur. */
internal class KeyframeClock(private val intervalMs: Long) {
    private var last = Long.MIN_VALUE

    /** [forced]: kodlayıcı bu kareyi zaten anahtar kare yapacak. */
    fun due(now: Long, forced: Boolean = false): Boolean {
        val due = forced || last == Long.MIN_VALUE || now - last >= intervalMs
        if (due) last = now
        return due
    }
}

/**
 * Kodlayıcıdan belirli aralıkla anahtar kare ister (kitaplıkta bunun ayarı yok).
 * Yalnızca telefonun donanım kodlayıcılarını (H264 gibi) sarar; yazılım kodlayıcılar olduğu gibi kalır.
 */
internal class KeyframeEncoderFactory(private val base: VideoEncoderFactory, private val intervalMs: Long) : VideoEncoderFactory {
    override fun createEncoder(info: VideoCodecInfo): VideoEncoder? {
        val encoder = base.createEncoder(info) ?: return null
        return if (encoder is WrappedNativeVideoEncoder) encoder else Timed(encoder, intervalMs)
    }
    override fun getSupportedCodecs(): Array<VideoCodecInfo> = base.supportedCodecs
    override fun getImplementations(): Array<VideoCodecInfo> = base.implementations
    override fun getEncoderSelector(): VideoEncoderFactory.VideoEncoderSelector? = base.encoderSelector

    private class Timed(private val e: VideoEncoder, intervalMs: Long) : VideoEncoder {
        private val clock = KeyframeClock(intervalMs)
        private val key = VideoEncoder.EncodeInfo(arrayOf(EncodedImage.FrameType.VideoFrameKey))

        override fun encode(frame: VideoFrame, info: VideoEncoder.EncodeInfo): VideoCodecStatus {
            val forced = info.frameTypes.any { it == EncodedImage.FrameType.VideoFrameKey }
            return e.encode(frame, if (clock.due(SystemClock.elapsedRealtime(), forced)) key else info)
        }
        override fun isHardwareEncoder() = e.isHardwareEncoder
        override fun initEncode(settings: VideoEncoder.Settings, callback: VideoEncoder.Callback): VideoCodecStatus = e.initEncode(settings, callback)
        override fun release(): VideoCodecStatus = e.release()
        override fun setRateAllocation(allocation: VideoEncoder.BitrateAllocation, framerate: Int): VideoCodecStatus = e.setRateAllocation(allocation, framerate)
        override fun setRates(parameters: VideoEncoder.RateControlParameters): VideoCodecStatus = e.setRates(parameters)
        override fun getScalingSettings(): VideoEncoder.ScalingSettings = e.scalingSettings
        override fun getResolutionBitrateLimits(): Array<VideoEncoder.ResolutionBitrateLimits> = e.resolutionBitrateLimits
        override fun getImplementationName(): String = e.implementationName
        override fun getEncoderInfo(): VideoEncoder.EncoderInfo = e.encoderInfo
    }
}
