package com.lexi.akis.stream

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Yayının durumu. */
sealed interface Phase {
    data object Idle : Phase
    data object Connecting : Phase
    data class Live(val since: Long) : Phase
    data class Error(val message: String) : Phase
}

/** Yayına giden görüntü: ekran ya da hazır bir sahne. */
enum class Scene { SCREEN, BRB, END }

/** Giden görüntünün önizleme kaynağı: yayın motoru sağlar, Stüdyo bağlanır. */
interface Preview {
    val eglContext: org.webrtc.EglBase.Context
    val frameWidth: Int
    val frameHeight: Int
    fun add(sink: org.webrtc.VideoSink)
    fun remove(sink: org.webrtc.VideoSink)
}

/** Arayüzün izlediği canlı durum (servis yazar, Stüdyo okur). */
object Live {
    var phase by mutableStateOf<Phase>(Phase.Idle)
    /** Son ölçülen gönderim hızı. */
    var kbps by mutableIntStateOf(0)
    /** Süren ya da son yayının sağlık özeti; hiç yayın yapılmadıysa null. */
    var health by mutableStateOf<Health?>(null)
    /** Seçili sahne (Stüdyo yazar, yayın motoru okur). Yayın bitince ekrana döner. */
    var scene by mutableStateOf(Scene.SCREEN)
    /** Yayın sürerken giden görüntünün önizleme kaynağı; yoksa null. */
    var preview by mutableStateOf<Preview?>(null)
    /** Giden görüntünün boyutu (yön değişince güncellenir; önizleme oranı buna bakar). */
    var frameSize by mutableStateOf(0 to 0)
    /** Akış ekranda mı (balon o sırada gizlenir). Ana iş parçacığında değişir. */
    var appVisible = false
        set(value) { field = value; appVisibleListeners.toList().forEach { it(value) } }
    val appVisibleListeners = mutableListOf<(Boolean) -> Unit>()
    val busy: Boolean get() = phase is Phase.Connecting || phase is Phase.Live
}
