package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import kotlin.math.min
import kotlin.math.roundToInt

const val CROP_OUTPUT_SIZE = 1024

/** Draws [bitmap] as seen through the unit crop frame, scaled to a square of [out] pixels. */
fun Canvas.drawCropped(bitmap: Bitmap, crop: CropState, out: Float, paint: Paint?) {
    val quarterTurn = crop.turns % 2 != 0
    val w = if (quarterTurn) bitmap.height else bitmap.width
    val h = if (quarterTurn) bitmap.width else bitmap.height
    val fit = min(1f / w, 1f / h) * crop.multiplier * out

    save()
    translate(out / 2f + crop.offsetX * out, out / 2f + crop.offsetY * out)
    rotate(crop.rotation)
    if (crop.mirror) scale(-1f, 1f)
    scale(fit, fit)
    drawBitmap(bitmap, -bitmap.width / 2f, -bitmap.height / 2f, paint)
    restore()
}

fun Bitmap.cropped(crop: CropState, out: Int = CROP_OUTPUT_SIZE): Bitmap {
    val result = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888)
    Canvas(result).drawCropped(this, crop, out.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

    val x = (crop.left * out).roundToInt().coerceIn(0, out - 1)
    val y = (crop.top * out).roundToInt().coerceIn(0, out - 1)
    val w = ((crop.right - crop.left) * out).roundToInt().coerceIn(1, out - x)
    val h = ((crop.bottom - crop.top) * out).roundToInt().coerceIn(1, out - y)
    // w and h are capped to out - x and out - y, so a full size means no offset.
    if (w == out && h == out) return result
    return Bitmap.createBitmap(result, x, y, w, h).also { if (it !== result) result.recycle() }
}

private const val MIN_FRAME = 0.12f

/** The rectangle handle being dragged. */
enum class FrameHandle { TOP_LEFT, TOP, TOP_RIGHT, RIGHT, BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT }

/** Moves one edge or corner of the crop rectangle by ([dx], [dy]) frame units, keeping the locked aspect ratio. */
fun CropState.resized(handle: FrameHandle, dx: Float, dy: Float): CropState {
    var l = left
    var t = top
    var r = right
    var b = bottom
    val movesLeft = handle in listOf(FrameHandle.TOP_LEFT, FrameHandle.LEFT, FrameHandle.BOTTOM_LEFT)
    val movesRight = handle in listOf(FrameHandle.TOP_RIGHT, FrameHandle.RIGHT, FrameHandle.BOTTOM_RIGHT)
    val movesTop = handle in listOf(FrameHandle.TOP_LEFT, FrameHandle.TOP, FrameHandle.TOP_RIGHT)
    val movesBottom = handle in listOf(FrameHandle.BOTTOM_LEFT, FrameHandle.BOTTOM, FrameHandle.BOTTOM_RIGHT)
    if (movesLeft) l = (l + dx).coerceIn(0f, r - MIN_FRAME)
    if (movesRight) r = (r + dx).coerceIn(l + MIN_FRAME, 1f)
    if (movesTop) t = (t + dy).coerceIn(0f, b - MIN_FRAME)
    if (movesBottom) b = (b + dy).coerceIn(t + MIN_FRAME, 1f)
    if (aspect <= 0f) return copy(left = l, top = t, right = r, bottom = b)

    val horizontalOnly = (movesLeft || movesRight) && !movesTop && !movesBottom
    val verticalOnly = (movesTop || movesBottom) && !movesLeft && !movesRight
    val cx = (l + r) / 2f
    val cy = (t + b) / 2f
    var w = r - l
    var h = b - t
    when {
        verticalOnly -> w = h * aspect
        else -> h = w / aspect
    }
    // Largest size that still fits inside the frame around the fixed point.
    if (horizontalOnly) {
        h = min(h, 2f * min(cy, 1f - cy))
        w = h * aspect
    } else if (verticalOnly) {
        w = min(w, 2f * min(cx, 1f - cx))
        h = w / aspect
    } else {
        val room = Offset(if (movesLeft) r else 1f - l, if (movesTop) b else 1f - t)
        if (w > room.x) w = room.x
        if (h > room.y) h = room.y
        if (w / h > aspect) w = h * aspect else h = w / aspect
    }
    w = w.coerceAtLeast(MIN_FRAME)
    h = w / aspect
    return when {
        horizontalOnly -> if (movesLeft) copy(left = r - w, right = r, top = cy - h / 2f, bottom = cy + h / 2f)
        else copy(left = l, right = l + w, top = cy - h / 2f, bottom = cy + h / 2f)
        verticalOnly -> if (movesTop) copy(top = b - h, bottom = b, left = cx - w / 2f, right = cx + w / 2f)
        else copy(top = t, bottom = t + h, left = cx - w / 2f, right = cx + w / 2f)
        else -> copy(
            left = if (movesLeft) r - w else l,
            right = if (movesLeft) r else l + w,
            top = if (movesTop) b - h else t,
            bottom = if (movesTop) b else t + h
        )
    }
}

/** Fits the largest centered rectangle of [ratio] (width / height) into the frame; 0 releases the lock. */
fun CropState.withAspect(ratio: Float): CropState {
    if (ratio <= 0f) return copy(aspect = 0f)
    val w = if (ratio >= 1f) 1f else ratio
    val h = if (ratio >= 1f) 1f / ratio else 1f
    return copy(aspect = ratio, left = (1f - w) / 2f, right = (1f + w) / 2f, top = (1f - h) / 2f, bottom = (1f + h) / 2f)
}
