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

/** Arayüzün izlediği canlı durum (servis yazar, Stüdyo okur). */
object Live {
    var phase by mutableStateOf<Phase>(Phase.Idle)
    /** Son ölçülen gönderim hızı. */
    var kbps by mutableIntStateOf(0)
    val busy: Boolean get() = phase is Phase.Connecting || phase is Phase.Live
}
