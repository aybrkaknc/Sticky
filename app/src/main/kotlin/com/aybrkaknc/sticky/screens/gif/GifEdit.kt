package com.aybrkaknc.sticky.screens.gif

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.withTranslation
import com.aybrkaknc.sticky.stickers.drawText
import androidx.compose.runtime.Immutable
import com.aybrkaknc.sticky.screens.sticker.CropState
import com.aybrkaknc.sticky.screens.sticker.cropped
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.stickers.decorate
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MIN_FRAME_MS
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_SIDE
import com.aybrkaknc.sticky.stickers.animated.ClipFrame
import com.aybrkaknc.sticky.stickers.animated.FrameSource
import com.aybrkaknc.sticky.stickers.animated.FrameStore
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Text or emoji drawn over the picture. [x] and [y] are percent of the sticker away from the centre. */
@Immutable
data class Overlay(
    val text: String,
    val emoji: Boolean = false,
    val size: Float = 48f,
    val color: Int = Color.WHITE,
    val x: Float = 0f,
    val y: Float = 30f
)

/** Everything the user can change and undo. */
@Immutable
data class GifEdit(
    val frames: List<ClipFrame>,
    val trimStart: Int = 0,
    val trimEnd: Int = frames.lastIndex,
    val crop: CropState = CropState(),
    val decoration: Decoration = Decoration(),
    val speed: Float = 1f,
    val minStep: Int = 1,
    val maxSide: Int = ANIMATED_SIDE,
    val overlays: List<Overlay> = emptyList(),
    val fadeInMs: Int = 0,
    val fadeOutMs: Int = 0
) {
    val active: List<ClipFrame> get() = frames.subList(trimStart.coerceIn(0, frames.lastIndex), trimEnd.coerceIn(0, frames.lastIndex) + 1)

    fun durationMs(frame: ClipFrame) = (frame.durationMs / speed).roundToInt().coerceAtLeast(ANIMATED_MIN_FRAME_MS)

    val totalMs get() = active.sumOf { durationMs(it) }

    /** Opacity of the [index]-th active frame once the fades are applied. */
    fun fadeAlpha(index: Int): Float {
        if (fadeInMs == 0 && fadeOutMs == 0) return 1f
        val list = active
        val i = index.coerceIn(0, list.lastIndex)
        val start = list.take(i).sumOf { durationMs(it) }
        val mid = start + durationMs(list[i]) / 2f
        val fadeIn = if (fadeInMs > 0) mid / fadeInMs else 1f
        val fadeOut = if (fadeOutMs > 0) (totalMs - mid) / fadeOutMs else 1f
        return minOf(1f, fadeIn, fadeOut).coerceIn(0f, 1f)
    }

    /** The same edit with a new frame list; the trim range is clamped to it. */
    fun withFrames(list: List<ClipFrame>, start: Int = trimStart, end: Int = trimEnd): GifEdit {
        if (list.isEmpty()) return this
        val last = list.lastIndex
        val s = start.coerceIn(0, last)
        return copy(frames = list, trimStart = s, trimEnd = end.coerceIn(s, last))
    }
}

/** Renders edited frames: crop to the square, then colour, adjustments and text. */
fun renderEdited(store: FrameStore, frame: ClipFrame, edit: GifEdit, side: Int = STICKER_SIZE, alpha: Float = 1f): Bitmap {
    val source = store.bitmap(frame.id)
    val square = source.cropped(edit.crop, STICKER_SIZE)
    source.recycle()
    var decorated = if (edit.decoration == Decoration()) square else square.decorateAndRecycle(edit.decoration)
    if (edit.overlays.isNotEmpty()) {
        val canvas = Canvas(decorated)
        edit.overlays.filter { it.text.isNotBlank() }.forEach { layer ->
            canvas.withTranslation(STICKER_SIZE * layer.x / 100f, STICKER_SIZE * layer.y / 100f) {
                drawText(layer.text, layer.size, if (layer.emoji) 0f else layer.size * TEXT_STROKE_RATIO, layer.color, Color.BLACK)
            }
        }
    }
    if (alpha < 1f) {
        val faded = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        Canvas(faded).drawBitmap(decorated, 0f, 0f, Paint().apply { this.alpha = (alpha * 255).roundToInt() })
        decorated.recycle()
        decorated = faded
    }
    if (side == STICKER_SIZE) return decorated
    return Bitmap.createScaledBitmap(decorated, side, side, true).also { if (it !== decorated) decorated.recycle() }
}

private const val TEXT_STROKE_RATIO = 0.2f

private fun Bitmap.decorateAndRecycle(decoration: Decoration): Bitmap {
    val result = decorate(decoration)
    recycle()
    return result
}

/** The edit rendered once at full size and parked on disk, so every size attempt only has to scale and encode. */
class RenderedFrames private constructor(
    private val rendered: FrameStore,
    private val durations: List<Int>
) : FrameSource {
    override val count get() = durations.size

    override fun durationMs(index: Int) = durations[index]

    override fun pixels(index: Int, side: Int): IntArray {
        val pixels = rendered.read(index)
        if (side == STICKER_SIZE) return pixels
        val full = Bitmap.createBitmap(pixels, STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        val scaled = Bitmap.createScaledBitmap(full, side, side, true)
        val out = IntArray(side * side)
        scaled.getPixels(out, 0, side, 0, 0, side, side)
        full.recycle()
        if (scaled !== full) scaled.recycle()
        return out
    }

    fun release() = rendered.clear()

    companion object {
        suspend fun create(
            store: FrameStore,
            edit: GifEdit,
            dir: File,
            onProgress: (Float) -> Unit = {}
        ): RenderedFrames {
            val rendered = FrameStore(dir, STICKER_SIZE, STICKER_SIZE)
            val frames = edit.active
            try {
                frames.forEachIndexed { index, frame ->
                    currentCoroutineContext().ensureActive()
                    val bitmap = renderEdited(store, frame, edit, alpha = edit.fadeAlpha(index))
                    val pixels = IntArray(STICKER_SIZE * STICKER_SIZE)
                    bitmap.getPixels(pixels, 0, STICKER_SIZE, 0, 0, STICKER_SIZE, STICKER_SIZE)
                    bitmap.recycle()
                    rendered.write(index, pixels)
                    onProgress((index + 1f) / frames.size)
                }
            } catch (e: CancellationException) {
                rendered.clear()
                throw e
            }
            return RenderedFrames(rendered, frames.map { edit.durationMs(it) })
        }
    }
}
