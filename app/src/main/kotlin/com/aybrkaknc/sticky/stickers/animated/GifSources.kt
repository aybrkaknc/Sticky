package com.aybrkaknc.sticky.stickers.animated

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.aybrkaknc.sticky.util.AppLog
import com.bumptech.glide.Glide
import com.bumptech.glide.gifdecoder.GifDecoder
import com.bumptech.glide.gifdecoder.GifHeaderParser
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt

private const val DEFAULT_DELAY_MS = 100
private const val MIN_GIF_DELAY_MS = 20
private const val VIDEO_FPS = 15

/** Kinds of source the GIF editor accepts. */
enum class GifSourceKind { ANIMATED, VIDEO, PHOTOS }

private class ClipBuilder(context: Context) {
    private val dir = File(context.cacheDir, "gif_edit/${System.nanoTime()}")
    private var store: FrameStore? = null
    private val frames = ArrayList<ClipFrame>()

    fun add(bitmap: Bitmap, durationMs: Int) {
        val target = store ?: run {
            val scale = minOf(1f, CLIP_MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height))
            FrameStore(
                dir,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            ).also { store = it }
        }
        val scaled = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        Canvas(scaled).drawBitmap(
            bitmap,
            null,
            RectF(0f, 0f, target.width.toFloat(), target.height.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        val pixels = IntArray(target.width * target.height)
        scaled.getPixels(pixels, 0, target.width, 0, 0, target.width, target.height)
        scaled.recycle()
        val id = frames.size
        target.write(id, pixels)
        frames.add(ClipFrame(id, durationMs))
    }

    fun build(): GifClip? = store?.takeIf { frames.isNotEmpty() }?.let { GifClip(it, frames.toList()) }
}

/** Reads a GIF or an animated WebP. Clips longer than the limits lose their end. */
fun loadAnimated(context: Context, uri: Uri, onProgress: (Float) -> Unit = {}): GifClip? {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val builder = ClipBuilder(context)
    if (bytes.size > 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP") {
        decodeWebp(bytes, builder, onProgress)
    } else {
        decodeGif(bytes, builder, onProgress)
    }
    return builder.build()
}

/** Decodes every frame of an animated WebP; used for re-editing saved stickers too. */
fun loadAnimatedBytes(context: Context, bytes: ByteArray): GifClip? {
    val builder = ClipBuilder(context)
    decodeWebp(bytes, builder) {}
    return builder.build()
}

private fun decodeWebp(bytes: ByteArray, builder: ClipBuilder, onProgress: (Float) -> Unit) {
    val handle = AnimWebp.decoderCreate(bytes)
    if (handle == 0L) return
    try {
        val (width, height, count) = AnimWebp.decoderInfo(handle).let { Triple(it[0], it[1], it[2]) }
        val pixels = IntArray(width * height)
        var previous = 0
        var total = 0
        for (index in 0 until count) {
            val end = AnimWebp.decoderNext(handle, pixels)
            if (end < 0 || index >= CLIP_MAX_FRAMES || total >= ANIMATED_MAX_MS) break
            val duration = (end - previous).coerceAtLeast(ANIMATED_MIN_FRAME_MS)
            previous = end
            total += duration
            builder.add(Bitmap.createBitmap(pixels.copyOf(), width, height, Bitmap.Config.ARGB_8888), duration)
            onProgress((index + 1f) / count)
        }
    } finally {
        AnimWebp.decoderRelease(handle)
    }
}

internal class SimpleBitmapProvider : GifDecoder.BitmapProvider {
    override fun obtain(width: Int, height: Int, config: Bitmap.Config): Bitmap = Bitmap.createBitmap(width, height, config)
    override fun release(bitmap: Bitmap) = Unit
    override fun obtainByteArray(size: Int) = ByteArray(size)
    override fun release(bytes: ByteArray) = Unit
    override fun obtainIntArray(size: Int) = IntArray(size)
    override fun release(array: IntArray) = Unit
}

private fun decodeGif(bytes: ByteArray, builder: ClipBuilder, onProgress: (Float) -> Unit) {
    val header = GifHeaderParser().setData(bytes).parseHeader()
    if (header.numFrames <= 0) return
    val decoder = StandardGifDecoder(SimpleBitmapProvider(), header, ByteBuffer.wrap(bytes), 1)
    var total = 0
    for (index in 0 until header.numFrames) {
        if (index >= CLIP_MAX_FRAMES || total >= ANIMATED_MAX_MS) break
        decoder.advance()
        val frame = decoder.nextFrame ?: break
        val delay = decoder.getDelay(index).let { if (it < MIN_GIF_DELAY_MS) DEFAULT_DELAY_MS else it }
        total += delay
        builder.add(frame, delay)
        onProgress((index + 1f) / header.numFrames)
    }
    decoder.clear()
}

/** Length of a video in milliseconds, or 0 when it cannot be read. */
fun videoDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    val fromRetriever = try {
        if (uri.scheme == "file") retriever.setDataSource(uri.path) else retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
        AppLog.log("video", "duration read failed", e)
        0L
    } finally {
        retriever.release()
    }
    if (fromRetriever > 0) return fromRetriever
    // Some clips (short Twitter GIFs) are not readable by the system parsers; the movie header still holds the length.
    return uri.path?.takeIf { uri.scheme == "file" }?.let { mp4HeaderDurationMs(File(it)) } ?: 0L
}

/** Samples [startMs] to [endMs] of a video at a fixed rate; the range is capped to the WhatsApp limit. */
fun loadVideo(context: Context, uri: Uri, startMs: Long, endMs: Long, onProgress: (Float) -> Unit = {}): GifClip? {
    val builder = ClipBuilder(context)
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: CLIP_MAX_SIDE
        var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: CLIP_MAX_SIDE
        if (rotation == 90 || rotation == 270) width = height.also { height = width }
        val scale = minOf(1f, CLIP_MAX_SIDE.toFloat() / maxOf(width, height))
        val scaledWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val scaledHeight = (height * scale).roundToInt().coerceAtLeast(1)

        val stepMs = 1000 / VIDEO_FPS
        val length = (endMs - startMs).coerceIn(0, ANIMATED_MAX_MS.toLong())
        val count = (length / stepMs).toInt().coerceIn(1, CLIP_MAX_FRAMES)
        for (index in 0 until count) {
            val timeUs = (startMs + index * stepMs) * 1000
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, scaledWidth, scaledHeight)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
            } ?: continue
            builder.add(frame, stepMs)
            onProgress((index + 1f) / count)
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
        AppLog.log("gif", "video frames failed: $uri", e)
        return null
    } finally {
        retriever.release()
    }
    return builder.build()
}

/** Turns still pictures into a slideshow where each one shows for [perPhotoMs]. */
fun loadPhotos(context: Context, uris: List<Uri>, perPhotoMs: Int, onProgress: (Float) -> Unit = {}): GifClip? {
    val builder = ClipBuilder(context)
    val limit = (ANIMATED_MAX_MS / perPhotoMs.coerceAtLeast(ANIMATED_MIN_FRAME_MS)).coerceIn(1, CLIP_MAX_FRAMES)
    uris.take(limit).forEachIndexed { index, uri ->
        val bitmap = runCatching {
            Glide.with(context).asBitmap().load(uri).override(CLIP_MAX_SIDE).submit().get()
        }.getOrNull() ?: return@forEachIndexed
        builder.add(bitmap, perPhotoMs)
        onProgress((index + 1f) / uris.size)
    }
    return builder.build()
}

/** Length from the "mvhd" box of an MP4 file, or null when there is none. Needs no codec support. */
private fun mp4HeaderDurationMs(file: File): Long? = runCatching {
    val head = file.inputStream().use { it.readNBytes(HEADER_SCAN_BYTES) }
    val at = (0..head.size - MVHD_MIN).firstOrNull {
        head[it] == 'm'.code.toByte() && head[it + 1] == 'v'.code.toByte() && head[it + 2] == 'h'.code.toByte() && head[it + 3] == 'd'.code.toByte()
    } ?: return@runCatching null
    val buffer = ByteBuffer.wrap(head, at + 4, head.size - at - 4)
    val version = buffer.get().toInt()
    buffer.position(buffer.position() + 3)
    val timescale: Long
    val duration: Long
    if (version == 1) {
        buffer.position(buffer.position() + 16)
        timescale = buffer.int.toLong() and 0xFFFFFFFFL
        duration = buffer.long
    } else {
        buffer.position(buffer.position() + 8)
        timescale = buffer.int.toLong() and 0xFFFFFFFFL
        duration = buffer.int.toLong() and 0xFFFFFFFFL
    }
    if (timescale > 0) duration * 1000L / timescale else null
}.getOrNull()

private const val HEADER_SCAN_BYTES = 65536
private const val MVHD_MIN = 40
