package com.lexi.akis.data

import android.content.Context
import android.util.Log
import com.lexi.akis.BuildConfig
import java.io.File
import java.util.Date

/** Uygulama çökerse hatanın dökümünü telefona yazar; Ayarlar'dan kopyalanabilir. */
object CrashLog {
    private const val FILE = "son-hata.txt"
    private const val MAX = 12_000
    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                // Çok uzun dökümler (sonsuz döngü gibi) kırpılır: baş kısmı nedeni göstermeye yeter
                File(app.filesDir, FILE).writeText("Akış ${BuildConfig.VERSION_NAME} · ${Date()} · ${thread.name}\n${Log.getStackTraceString(error).take(MAX)}")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(ctx: Context): String? = runCatching { File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText()?.take(MAX + 200) }.getOrNull()

    fun clear(ctx: Context) { runCatching { File(ctx.filesDir, FILE).delete() } }
}
