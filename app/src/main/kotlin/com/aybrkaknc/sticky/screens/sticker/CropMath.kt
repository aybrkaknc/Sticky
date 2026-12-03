package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.min

const val CROP_OUTPUT_SIZE = 1024

/** Draws [bitmap] as seen through the unit crop frame, scaled to a square of [out] pixels. */
fun Canvas.drawCropped(bitmap: Bitmap, crop: CropState, out: Float, paint: Paint?) {
    val quarterTurn = crop.rotation % 180 != 0
    val w = if (quarterTurn) bitmap.height else bitmap.width
    val h = if (quarterTurn) bitmap.width else bitmap.height
    val fit = min(1f / w, 1f / h) * crop.multiplier * out

    save()
    translate(out / 2f + crop.offsetX * out, out / 2f + crop.offsetY * out)
    rotate(crop.rotation.toFloat())
    if (crop.mirror) scale(-1f, 1f)
    scale(fit, fit)
    drawBitmap(bitmap, -bitmap.width / 2f, -bitmap.height / 2f, paint)
    restore()
}

fun Bitmap.cropped(crop: CropState, out: Int = CROP_OUTPUT_SIZE): Bitmap {
    val result = Bitmap.createBitmap(out, out, Bitmap.Config.ARGB_8888)
    Canvas(result).drawCropped(this, crop, out.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    return result
}
