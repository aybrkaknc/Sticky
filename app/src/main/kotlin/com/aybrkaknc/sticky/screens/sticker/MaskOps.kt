package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val RING_STEPS = 24
private const val EDGE_SOFTNESS = 0.6f

/** Selection masks are bitmaps whose alpha channel is the selection; the color channels do not matter. */
internal object MaskOps {
    /**
     * Turns logits into an alpha mask of [width] x [height]. Each pixel reads the logits with bilinear sampling
     * before the threshold, so the edge stays smooth instead of showing the coarse grid of the model.
     */
    fun fromLogits(logits: FloatArray, side: Int, threshold: Float, width: Int, height: Int): Bitmap {
        val pixels = IntArray(width * height)
        val last = side - 1
        for (y in 0 until height) {
            val fy = ((y + 0.5f) * side / height - 0.5f).coerceIn(0f, last.toFloat())
            val y0 = fy.toInt()
            val y1 = minOf(y0 + 1, last)
            val ty = fy - y0
            for (x in 0 until width) {
                val fx = ((x + 0.5f) * side / width - 0.5f).coerceIn(0f, last.toFloat())
                val x0 = fx.toInt()
                val x1 = minOf(x0 + 1, last)
                val tx = fx - x0
                val top = logits[y0 * side + x0] * (1 - tx) + logits[y0 * side + x1] * tx
                val bottom = logits[y1 * side + x0] * (1 - tx) + logits[y1 * side + x1] * tx
                val logit = top * (1 - ty) + bottom * ty
                val alpha = ((logit - threshold) * EDGE_SOFTNESS + 0.5f).coerceIn(0f, 1f)
                pixels[y * width + x] = (alpha * 255f).toInt() shl 24
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    fun scaled(mask: Bitmap, width: Int, height: Int): Bitmap =
        if (mask.width == width && mask.height == height) mask else Bitmap.createScaledBitmap(mask, width, height, true)

    /** Grows the selected area by [radius] pixels. */
    fun dilate(mask: Bitmap, radius: Float): Bitmap {
        if (radius < 0.5f) return mask
        val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(mask, 0f, 0f, paint)
        for (step in 0 until RING_STEPS) {
            val angle = 2.0 * PI * step / RING_STEPS
            canvas.drawBitmap(mask, (radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat(), paint)
        }
        return out
    }

    /** Flips selected and unselected. */
    fun inverted(mask: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
        return out
    }

    /** Shrinks the selected area by [radius] pixels. */
    fun eroded(mask: Bitmap, radius: Float): Bitmap {
        if (radius < 0.5f) return mask
        return inverted(dilate(inverted(mask), radius))
    }

    /** Spreads the edge over about [radius] pixels, half inside and half outside. */
    fun blurred(mask: Bitmap, radius: Float): Bitmap {
        if (radius < 0.5f) return mask
        val offset = IntArray(2)
        val soft = mask.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) }, offset)
        val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(soft, offset[0].toFloat(), offset[1].toFloat(), Paint())
        soft.recycle()
        return out
    }

    /** [base] with only the selected part left. */
    fun applied(base: Bitmap, mask: Bitmap): Bitmap {
        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(out).drawBitmap(
            scaled(mask, base.width, base.height),
            0f,
            0f,
            Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        )
        return out
    }

    /** A translucent shade over everything that is not selected, with an accent line along the edge. */
    fun shade(mask: Bitmap, accent: Int, shadeAlpha: Int, lineWidth: Float): Bitmap {
        val outside = inverted(mask)
        val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(outside, 0f, 0f, Paint().apply { alpha = shadeAlpha })
        outside.recycle()

        val ring = dilate(mask, lineWidth)
        Canvas(ring).drawBitmap(
            eroded(mask, lineWidth),
            0f,
            0f,
            Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        )
        canvas.drawBitmap(ring, 0f, 0f, Paint().apply { colorFilter = PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN) })
        return out
    }
}
