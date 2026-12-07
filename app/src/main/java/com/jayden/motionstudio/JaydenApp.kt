package com.jayden.motionstudio

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date

/** Mencatat crash ke file supaya penyebabnya bisa dibaca saat app dibuka lagi. */
object CrashLogger {
    private const val FILE = "crash.log"
    /** Diisi renderer saat GL siap (mis. "Adreno (TM) 640 | OpenGL ES 3.2 ..."). */
    @Volatile var gpuInfo: String = "belum diketahui"

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                File(app.filesDir, FILE).writeText(
                    "Waktu: ${Date()}\nThread: ${thread.name}\n" +
                        "Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                        "GPU: $gpuInfo\n\n$sw"
                )
            }
            previous?.uncaughtException(thread, e)
        }
    }

    fun read(ctx: Context): String? = runCatching {
        File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText()
    }.getOrNull()

    fun clear(ctx: Context) { runCatching { File(ctx.filesDir, FILE).delete() } }
}

class JaydenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}
