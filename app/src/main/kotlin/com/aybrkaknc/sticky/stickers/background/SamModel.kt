package com.aybrkaknc.sticky.stickers.background

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * SAM 2.1 Hiera-Tiny (Meta, Apache-2.0) in LiteRT format by litert-community: an image encoder and a mask
 * decoder. Downloaded once on demand and checked by SHA-256; never bundled in the APK.
 */
object SamModel {
    private class Part(val name: String, val url: String, val sha256: String, val size: Long)

    private const val BASE = "https://huggingface.co/litert-community"
    private val parts = listOf(
        Part(
            name = "sam2_encoder_v2_fp16.tflite",
            url = "$BASE/SAM2.1-Hiera-Tiny-Image-Encoder/resolve/main/sam2_tiny_image_encoder_v2_fp16.tflite",
            sha256 = "9f87693052c7c9bee2271f86d947420d7409ef0c2bec36c1885335afab90f6be",
            size = 80_278_528L
        ),
        Part(
            name = "sam2_decoder_v2_fp16.tflite",
            url = "$BASE/SAM2.1-Hiera-Tiny-Mask-Decoder/resolve/main/sam2_tiny_mask_decoder_v2_fp16.tflite",
            sha256 = "80d668b19156c548f31a8c8eb3cc1da2127de36e24e96ef923467a1e54c99e76",
            size = 16_968_160L
        )
    )
    private val totalBytes = parts.sumOf { it.size }

    /** Download size in megabytes, for the screen. */
    val sizeMb get() = (totalBytes / MB).toInt()

    private fun dir(context: Context) = File(context.filesDir, "models/sam")

    fun encoder(context: Context) = File(dir(context), parts[0].name)

    fun decoder(context: Context) = File(dir(context), parts[1].name)

    fun isReady(context: Context) = parts.all { File(dir(context), it.name).length() == it.size }

    /** Reports the share of the whole download that is done. A cancelled coroutine removes the partial file. */
    suspend fun download(context: Context, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        dir(context).mkdirs()
        var done = 0L
        for (part in parts) {
            val target = File(dir(context), part.name)
            if (target.length() == part.size) {
                done += part.size
                continue
            }
            downloadPart(part, target, done, onProgress)
            done += part.size
        }
    }

    private suspend fun downloadPart(part: Part, target: File, before: Long, onProgress: (Float) -> Unit) {
        val partial = File(target.path + ".part")
        val connection = (URL(part.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        var complete = false
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(connection.inputStream, digest).use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var read = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        onProgress(((before + read).toFloat() / totalBytes).coerceAtMost(1f))
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (hash != part.sha256) throw IOException("checksum mismatch")
            if (!partial.renameTo(target)) throw IOException("rename failed")
            complete = true
        } finally {
            if (!complete) partial.delete()
            connection.disconnect()
        }
    }

    private const val MB = 1_000_000L
    private const val TIMEOUT_MS = 30_000
    private const val BUFFER = 64 * 1024
}
