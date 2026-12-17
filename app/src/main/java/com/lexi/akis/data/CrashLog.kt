package com.lexi.akis.data

import android.content.Context
import android.util.Log
import com.lexi.akis.BuildConfig
import java.io.File
import java.util.Date

/** Uygulama çökerse hatanın dökümünü telefona yazar; Ayarlar'dan kopyalanabilir. */
object CrashLog {
    private const val FILE = "son-hata.txt"
    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(app.filesDir, FILE).writeText("Akış ${BuildConfig.VERSION_NAME} · ${Date()} · ${thread.name}\n${Log.getStackTraceString(error)}")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(ctx: Context): String? = runCatching { File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(ctx: Context) { runCatching { File(ctx.filesDir, FILE).delete() } }
}
