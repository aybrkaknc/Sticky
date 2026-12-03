package com.aybrkaknc.sticky.stickers

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.core.graphics.withTranslation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

const val STICKER_SIZE = 512
private const val OUTLINE_STEPS = 36

enum class StickerFilter(val saturation: Float, val brightness: Float) {
    ORIGINAL(1f, 0f),
    VIVID(1.5f, 0f),
    FADED(0.55f, 22f),
    MONO(0f, 0f);

    fun colorFilter() = ColorMatrixColorFilter(
        ColorMatrix().apply {
            setSaturation(saturation)
            if (brightness != 0f) postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f, 0f, 0f, 0f, brightness,
                        0f, 1f, 0f, 0f, brightness,
                        0f, 0f, 1f, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    )
}

/** Everything the Decorate step can change. Widths are in pixels of the 512 px sticker. */
data class Decoration(
    val filter: StickerFilter = StickerFilter.ORIGINAL,
    val outlineWidth: Int = 0,
    val outlineColor: Int = Color.WHITE,
    val shadowBlur: Int = 0,
    val shadowOpacity: Int = 90,
    val text: String = "",
    val textSize: Float = 48f,
    val textStroke: Float = 10f,
    val textFill: Int = Color.WHITE,
    val textStrokeColor: Int = Color.BLACK
)

/** Room kept free around the subject so outline and shadow are not clipped. */
fun Decoration.margin() = outlineWidth + if (shadowBlur > 0) shadowBlur * 2 else 0

/** Renders [this] centered on a transparent 512x512 canvas with [decoration] applied. */
fun Bitmap.decorate(decoration: Decoration): Bitmap {
    val inner = (STICKER_SIZE - 2 * decoration.margin()).coerceAtLeast(96).toFloat()
    val scale = min(inner / width, inner / height)
    val w = width * scale
    val h = height * scale
    val dst = RectF((STICKER_SIZE - w) / 2, (STICKER_SIZE - h) / 2, (STICKER_SIZE + w) / 2, (STICKER_SIZE + h) / 2)

    val subject = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(subject).drawBitmap(
        this,
        null,
        dst,
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = decoration.filter.colorFilter()
        }
    )

    val body = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val bodyCanvas = Canvas(body)
    if (decoration.outlineWidth > 0) {
        val tint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(decoration.outlineColor, PorterDuff.Mode.SRC_IN)
        }
        for (radius in listOf(decoration.outlineWidth / 2f, decoration.outlineWidth.toFloat())) {
            for (i in 0 until OUTLINE_STEPS) {
                val angle = 2 * PI * i / OUTLINE_STEPS
                bodyCanvas.drawBitmap(subject, (radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat(), tint)
            }
        }
    }
    bodyCanvas.drawBitmap(subject, 0f, 0f, null)
    subject.recycle()

    val result = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    if (decoration.shadowBlur > 0) {
        val offset = IntArray(2)
        val shadow = body.extractAlpha(
            Paint().apply { maskFilter = BlurMaskFilter(decoration.shadowBlur.toFloat(), BlurMaskFilter.Blur.NORMAL) },
            offset
        )
        canvas.drawBitmap(
            shadow,
            offset[0].toFloat(),
            offset[1] + decoration.shadowBlur / 2f,
            Paint().apply { color = Color.argb(decoration.shadowOpacity * 255 / 100, 0, 0, 0) }
        )
        shadow.recycle()
    }
    canvas.drawBitmap(body, 0f, 0f, null)
    body.recycle()

    if (decoration.text.isNotBlank()) canvas.withTranslation(0f, STICKER_SIZE * 0.3f) {
        drawText(
            text = decoration.text,
            size = decoration.textSize,
            stroke = decoration.textStroke,
            fillColor = decoration.textFill,
            strokeColor = decoration.textStrokeColor
        )
    }
    return result
}
