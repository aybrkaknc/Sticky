package com.aybrkaknc.sticky.util

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_BYTES = 200_000L

/** A small log file the user can read in Settings, so problems on a phone can be found without a computer. */
object AppLog {
    private var file: File? = null

    fun init(context: Context) {
        file = File(context.applicationContext.filesDir, "app.log")
    }

    @Synchronized
    fun log(tag: String, message: String, error: Throwable? = null) {
        if (error != null) Log.e(tag, message, error) else Log.i(tag, message)
        val target = file ?: return
        runCatching {
            if (target.length() > MAX_BYTES) target.writeText(target.readText().takeLast((MAX_BYTES / 2).toInt()))
            val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
            val reason = error?.let { " | ${it.javaClass.simpleName}: ${it.message}".take(MAX_LINE) }.orEmpty()
            target.appendText("$time $tag: ${message.take(MAX_LINE)}$reason\n")
        }
    }

    @Synchronized
    fun read(): String = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }.orEmpty()

    @Synchronized
    fun clear() {
        file?.delete()
    }
}

private const val MAX_LINE = 1500
