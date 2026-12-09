package com.aybrkaknc.sticky.stickers.animated

import android.content.Context
import android.net.Uri
import com.bumptech.glide.gifdecoder.GifHeaderParser
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer

private const val MAX_READ_BYTES = 20_000_000
private const val READ_CHUNK = 8192
private const val WEBP_FLAGS_OFFSET = 20
private const val WEBP_ANIMATION_FLAG = 0x02
private const val MIN_GIF_DELAY_MS = 20
private const val DEFAULT_GIF_DELAY_MS = 100

/**
 * An incoming animated picture, copied to [file]. [ready] means it already fits WhatsApp's limits:
 * a WebP can be saved as it is, a GIF only needs converting to WebP.
 */
class AnimatedFile(val file: File, val fromGif: Boolean, val ready: Boolean)

/** True when an animated WebP already has the sticker size, a legal length and legal frame times. */
internal fun webpFits(width: Int, height: Int, durations: List<Int>) =
    width == ANIMATED_SIDE && height == ANIMATED_SIDE && durations.size >= 2 &&
        durations.all { it >= ANIMATED_MIN_FRAME_MS } && durations.sum() <= ANIMATED_MAX_MS

/** True when a GIF is square, not larger than a sticker and short enough to convert without cropping or cutting. */
internal fun gifFits(width: Int, height: Int, delays: List<Int>) =
    width == height && width in 1..ANIMATED_SIDE && delays.size >= 2 && delays.sum() <= ANIMATED_MAX_MS

private fun InputStream.readCapped(): ByteArray? {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(READ_CHUNK)
    var total = 0
    while (true) {
        val read = read(chunk)
        if (read < 0) break
        total += read
        if (total > MAX_READ_BYTES) return null
        out.write(chunk, 0, read)
    }
    return out.toByteArray()
}

private fun ByteArray.startsWith(text: String, offset: Int = 0) =
    size >= offset + text.length && String(this, offset, text.length, Charsets.US_ASCII) == text

/** Frame times of the open decoder; empty for a canvas larger than a sticker, which can never fit. */
private fun frameTimes(handle: Long, width: Int, height: Int, count: Int): List<Int> {
    val durations = ArrayList<Int>(count)
    if (width * height > ANIMATED_SIDE * ANIMATED_SIDE) return durations
    val pixels = IntArray(width * height)
    var previous = 0
    for (index in 0 until count) {
        val end = AnimWebp.decoderNext(handle, pixels)
        if (end < 0) break
        durations.add(end - previous)
        previous = end
    }
    return durations
}

/** Whether an animated WebP already fits, or null when it cannot be decoded or has fewer than two frames. */
private fun webpReady(bytes: ByteArray): Boolean? {
    val handle = AnimWebp.decoderCreate(bytes)
    if (handle == 0L) return null
    try {
        val info = AnimWebp.decoderInfo(handle)
        val (width, height, count) = Triple(info[0], info[1], info[2])
        val durations = frameTimes(handle, width, height, count)
        return if (count < 2) null else bytes.size <= ANIMATED_MAX_BYTES && webpFits(width, height, durations)
    } finally {
        AnimWebp.decoderRelease(handle)
    }
}

/** Whether a GIF already fits, or null when it has fewer than two frames. */
private fun gifReady(bytes: ByteArray): Boolean? {
    val header = GifHeaderParser().setData(bytes).parseHeader()
    if (header.numFrames < 2) return null
    val decoder = StandardGifDecoder(SimpleBitmapProvider(), header, ByteBuffer.wrap(bytes), 1)
    val delays = List(header.numFrames) { index ->
        decoder.getDelay(index).let { if (it < MIN_GIF_DELAY_MS) DEFAULT_GIF_DELAY_MS else it }
    }
    return gifFits(header.width, header.height, delays)
}

private fun isAnimatedWebpHeader(bytes: ByteArray) =
    bytes.startsWith("RIFF") && bytes.startsWith("WEBP", 8) && bytes.size > WEBP_FLAGS_OFFSET &&
        bytes.startsWith("VP8X", 12) && bytes[WEBP_FLAGS_OFFSET].toInt() and WEBP_ANIMATION_FLAG != 0

/**
 * Copies [uri] to the cache and says whether it is an animated WebP or GIF, and whether it already fits.
 * Returns null for anything else: a still picture, a file that cannot be read, or one over 20 MB.
 */
suspend fun analyzeAnimated(context: Context, uri: Uri): AnimatedFile? = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readCapped() }
        val isGif = bytes?.startsWith("GIF8") == true
        val ready = when {
            bytes == null -> null
            isAnimatedWebpHeader(bytes) -> webpReady(bytes)
            isGif -> gifReady(bytes)
            else -> null
        }
        if (bytes == null || ready == null) {
            null
        } else {
            val folder = File(context.cacheDir, "ready").apply { mkdirs() }
            val file = File(folder, "${System.nanoTime()}.${if (isGif) "gif" else "webp"}")
            file.writeBytes(bytes)
            AnimatedFile(file, fromGif = isGif, ready = ready)
        }
    }.getOrNull()
}
