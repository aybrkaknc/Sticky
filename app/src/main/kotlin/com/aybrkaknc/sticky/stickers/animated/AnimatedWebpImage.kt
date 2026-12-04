package com.aybrkaknc.sticky.stickers.animated

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

private const val PREVIEW_MAX_FRAMES = 60

private class PreviewFrame(val image: ImageBitmap, val durationMs: Int)

/** Decodes a few small frames; long clips keep every n-th frame so a grid of them stays light. */
private fun decodePreview(file: File, side: Int): List<PreviewFrame> {
    val handle = AnimWebp.decoderCreate(file.readBytes())
    if (handle == 0L) return emptyList()
    try {
        val info = AnimWebp.decoderInfo(handle)
        val width = info[0]
        val height = info[1]
        val count = info[2]
        val stride = ((count + PREVIEW_MAX_FRAMES - 1) / PREVIEW_MAX_FRAMES).coerceAtLeast(1)
        val pixels = IntArray(width * height)
        val frames = ArrayList<PreviewFrame>()
        var previous = 0
        var carried = 0
        for (index in 0 until count) {
            val end = AnimWebp.decoderNext(handle, pixels)
            if (end < 0) break
            carried += (end - previous).coerceAtLeast(ANIMATED_MIN_FRAME_MS)
            previous = end
            if (index % stride != 0) continue
            val full = Bitmap.createBitmap(pixels.copyOf(), width, height, Bitmap.Config.ARGB_8888)
            val small = Bitmap.createScaledBitmap(full, side, (side * height / width).coerceAtLeast(1), true)
            if (small !== full) full.recycle()
            frames.add(PreviewFrame(small.asImageBitmap(), carried))
            carried = 0
        }
        return frames
    } finally {
        AnimWebp.decoderRelease(handle)
    }
}

/** An animated WebP from a file, played with the same native decoder on every Android version. */
@Composable
fun AnimatedWebpImage(
    file: File,
    modifier: Modifier = Modifier,
    side: Int = 192,
    animate: Boolean = true,
    contentScale: ContentScale = ContentScale.Fit
) {
    val frames by produceState<List<PreviewFrame>?>(null, file.path, file.lastModified()) {
        value = withContext(Dispatchers.Default) { runCatching { decodePreview(file, side) }.getOrDefault(emptyList()) }
    }
    var index by remember { mutableIntStateOf(0) }

    LaunchedEffect(frames, animate) {
        val list = frames ?: return@LaunchedEffect
        if (!animate || list.size < 2) {
            index = 0
            return@LaunchedEffect
        }
        while (isActive) {
            for (i in list.indices) {
                index = i
                delay(list[i].durationMs.toLong())
            }
        }
    }

    frames?.getOrNull(index)?.let {
        Image(bitmap = it.image, contentDescription = null, contentScale = contentScale, modifier = modifier)
    }
}

/** True when the file is a WebP whose VP8X header has the animation flag. */
fun isAnimatedWebp(file: File): Boolean = runCatching {
    file.inputStream().use { input ->
        val head = ByteArray(21)
        input.read(head) == head.size &&
            String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(head, 8, 4, Charsets.US_ASCII) == "WEBP" &&
            String(head, 12, 4, Charsets.US_ASCII) == "VP8X" &&
            head[20].toInt() and 0x02 != 0
    }
}.getOrDefault(false)
