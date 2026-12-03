package com.aybrkaknc.sticky.stickers.background

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest

/**
 * U-2-Net (fp16) saliency model, Apache-2.0, https://huggingface.co/litert-community/U-2-Net.
 * Downloaded once on demand and verified by SHA-256; it is never bundled in the APK.
 */
object BackgroundModel {
    private const val URL_STRING =
        "https://huggingface.co/litert-community/U-2-Net/resolve/main/u2net_fp16.tflite"
    private const val SHA256 = "dd338f190a538ca3de9792b20b7617038cd56f8e440f38ff25da5554f32b9df2"
    private const val SIZE_BYTES = 88_230_272L

    fun file(context: Context) = File(context.filesDir, "models/u2net_fp16.tflite")

    fun isReady(context: Context) = file(context).exists()

    suspend fun download(context: Context, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val target = file(context)
        target.parentFile?.mkdirs()
        val partial = File(target.path + ".part")

        val connection = (URL(URL_STRING).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        var complete = false
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")

            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(connection.inputStream, digest).use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        onProgress((total.toFloat() / SIZE_BYTES).coerceAtMost(1f))
                    }
                }
            }

            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (hash != SHA256) throw IOException("checksum mismatch")
            if (!partial.renameTo(target)) throw IOException("rename failed")
            complete = true
        } finally {
            if (!complete) partial.delete()
            connection.disconnect()
        }
    }
}
