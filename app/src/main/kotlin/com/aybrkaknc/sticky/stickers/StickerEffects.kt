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
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.core.graphics.withTranslation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

const val STICKER_SIZE = 512
private const val OUTLINE_STEPS = 36
private const val FADE_LIFT = 0.25f

/** Colour looks for the picture. Each one is a single colour matrix, so [Decoration.filterStrength] can fade it in. */
enum class StickerFilter(private val build: () -> ColorMatrix) {
    ORIGINAL({ ColorMatrix() }),
    VIVID({ saturated(1.5f) }),
    FADED({ saturated(0.55f).apply { postConcat(channelMatrix(1f, 1f, 1f, 22f, 22f, 22f)) } }),
    MONO({ saturated(0f) }),
    WARM({ channelMatrix(1.08f, 1.02f, 0.9f, 10f, 0f, -10f) }),
    COOL({ channelMatrix(0.9f, 1f, 1.1f, -8f, 0f, 10f) }),
    SEPIA({
        ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }),
    RETRO({ saturated(0.75f).apply { postConcat(channelMatrix(1.05f, 1f, 0.9f, 18f, 8f, -4f)) } }),
    NOIR({ saturated(0f).apply { postConcat(contrast(1.35f)) } }),
    POP({ saturated(1.35f).apply { postConcat(contrast(1.2f)) } });

    /** The look at [strength] percent: a blend between "no change" and the full matrix. */
    fun matrix(strength: Int): ColorMatrix {
        val full = build().array
        val mix = strength.coerceIn(0, 100) / 100f
        val identity = ColorMatrix().array
        return ColorMatrix(FloatArray(full.size) { identity[it] + (full[it] - identity[it]) * mix })
    }
}

private fun saturated(value: Float) = ColorMatrix().apply { setSaturation(value) }

private fun channelMatrix(r: Float, g: Float, b: Float, rShift: Float, gShift: Float, bShift: Float) = ColorMatrix(
    floatArrayOf(
        r, 0f, 0f, 0f, rShift,
        0f, g, 0f, 0f, gShift,
        0f, 0f, b, 0f, bShift,
        0f, 0f, 0f, 1f, 0f
    )
)

private fun contrast(scale: Float) = channelMatrix(scale, scale, scale, 128f * (1f - scale), 128f * (1f - scale), 128f * (1f - scale))

/** Everything the Decorate step can change. Widths are in pixels of the 512 px sticker. */
data class Decoration(
    val filter: StickerFilter = StickerFilter.ORIGINAL,
    val filterStrength: Int = 100,
    val outlineWidth: Float = 0f,
    val outlineColor: Int = Color.WHITE,
    val outlineInside: Boolean = false,
    val shadowBlur: Int = 0,
    val shadowOpacity: Int = 90,
    val shadowOffsetX: Int = 0,
    val shadowOffsetY: Int = 0,
    val shadowColor: Int = Color.BLACK,
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0,
    val exposure: Int = 0,
    val highlights: Int = 0,
    val shadows: Int = 0,
    val tint: Int = 0,
    val fade: Int = 0,
    val sharpness: Int = 0,
    val vignette: Int = 0,
    val text: String = "",
    val textSize: Float = 48f,
    val textStroke: Float = 10f,
    val textFill: Int = Color.WHITE,
    val textStrokeColor: Int = Color.BLACK,
    /** Where the text sits, as a percent of the sticker away from the centre. */
    val textX: Float = 0f,
    val textY: Float = 30f
) {
    val adjusted get() = brightness != 0 || contrast != 0 || saturation != 0 || warmth != 0 || exposure != 0 ||
        highlights != 0 || shadows != 0 || tint != 0 || fade != 0 || sharpness != 0 || vignette != 0

    /** The same decoration with every Adjust slider back at zero. */
    fun withoutAdjustments() = copy(
        brightness = 0, contrast = 0, saturation = 0, warmth = 0, exposure = 0,
        highlights = 0, shadows = 0, tint = 0, fade = 0, sharpness = 0, vignette = 0
    )

    /** The chosen [filter] followed by the manual adjustments, as one color matrix. */
    fun colorFilter(): ColorMatrixColorFilter {
        val matrix = filter.matrix(filterStrength)
        matrix.postConcat(ColorMatrix().apply { setSaturation((1f + saturation / 100f).coerceAtLeast(0f)) })
        // Exposure is a gain in stops; the tint pushes green against magenta; fade lifts the blacks.
        val gain = 2f.pow(exposure / 100f)
        val magenta = tint / 100f
        val lift = fade / 100f * FADE_LIFT
        matrix.postConcat(
            channelMatrix(
                gain * (1f + magenta * 0.1f) * (1f - lift), gain * (1f - magenta * 0.2f) * (1f - lift), gain * (1f + magenta * 0.1f) * (1f - lift),
                lift * 255f, lift * 255f, lift * 255f
            )
        )
        val scale = 1f + contrast / 100f
        val shift = 128f * (1f - scale) + brightness * 1.28f
        val warm = warmth / 600f
        matrix.postConcat(
            ColorMatrix(
                floatArrayOf(
                    scale * (1f + warm), 0f, 0f, 0f, shift,
                    0f, scale, 0f, 0f, shift,
                    0f, 0f, scale * (1f - warm), 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        return ColorMatrixColorFilter(matrix)
    }
}

/** A shadow shows when it is blurred or pushed away from the subject; a hard shadow needs only an offset. */
val Decoration.hasShadow get() = shadowOpacity > 0 && (shadowBlur > 0 || shadowOffsetX != 0 || shadowOffsetY != 0)

/** Room kept free around the subject so outline and shadow are not clipped. */
fun Decoration.margin() = ceil(outlineWidth).toInt() +
    if (hasShadow) shadowBlur * 2 + max(abs(shadowOffsetX), abs(shadowOffsetY)) else 0

/** Draws [source] repeated around a circle of [width] pixels, tinted with [color]: a halo that follows the shape. */
private fun Canvas.drawGrown(source: Bitmap, width: Float, color: Int) {
    val tint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN) }
    for (radius in listOf(width / 2f, width)) {
        for (i in 0 until OUTLINE_STEPS) {
            val angle = 2 * PI * i / OUTLINE_STEPS
            drawBitmap(source, (radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat(), tint)
        }
    }
}

/** A ring of [width] pixels just inside the edge of [subject]: the empty area grown inwards and clipped to the subject. */
private fun Canvas.drawInnerRing(subject: Bitmap, width: Float, color: Int) {
    val empty = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(empty).apply {
        drawColor(Color.BLACK)
        drawBitmap(subject, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
    }
    val ring = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(ring).apply {
        drawGrown(empty, width, Color.BLACK)
        drawBitmap(subject, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    }
    empty.recycle()
    drawBitmap(ring, 0f, 0f, Paint().apply { colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN) })
    ring.recycle()
}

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
            colorFilter = decoration.colorFilter()
        }
    )
    subject.toneMapped(decoration.highlights, decoration.shadows)
    subject.sharpened(decoration.sharpness)
    subject.vignetted(dst, decoration.vignette)

    val body = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val bodyCanvas = Canvas(body)
    val outlined = decoration.outlineWidth > 0f
    if (outlined && !decoration.outlineInside) {
        bodyCanvas.drawGrown(subject, decoration.outlineWidth, decoration.outlineColor)
    }
    bodyCanvas.drawBitmap(subject, 0f, 0f, null)
    if (outlined && decoration.outlineInside) bodyCanvas.drawInnerRing(subject, decoration.outlineWidth, decoration.outlineColor)
    subject.recycle()

    val result = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    if (decoration.hasShadow) {
        val offset = IntArray(2)
        val blur = decoration.shadowBlur
        val shadow = body.extractAlpha(
            Paint().apply { if (blur > 0) maskFilter = BlurMaskFilter(blur.toFloat(), BlurMaskFilter.Blur.NORMAL) },
            offset
        )
        canvas.drawBitmap(
            shadow,
            offset[0] + decoration.shadowOffsetX.toFloat(),
            offset[1] + decoration.shadowOffsetY.toFloat(),
            Paint().apply {
                color = Color.argb(
                    decoration.shadowOpacity * 255 / 100,
                    Color.red(decoration.shadowColor),
                    Color.green(decoration.shadowColor),
                    Color.blue(decoration.shadowColor)
                )
            }
        )
        shadow.recycle()
    }
    canvas.drawBitmap(body, 0f, 0f, null)
    body.recycle()

    if (decoration.text.isNotBlank()) canvas.withTranslation(STICKER_SIZE * decoration.textX / 100f, STICKER_SIZE * decoration.textY / 100f) {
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

/** The pixels the text covers in the 512 px sticker, or null when there is no text. Measured by drawing it. */
fun Decoration.textBounds(): RectF? {
    if (text.isBlank()) return null
    val bitmap = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).withTranslation(STICKER_SIZE * textX / 100f, STICKER_SIZE * textY / 100f) {
        drawText(text = text, size = textSize, stroke = textStroke, fillColor = textFill, strokeColor = textStrokeColor)
    }
    val pixels = IntArray(STICKER_SIZE * STICKER_SIZE)
    bitmap.getPixels(pixels, 0, STICKER_SIZE, 0, 0, STICKER_SIZE, STICKER_SIZE)
    bitmap.recycle()
    var left = STICKER_SIZE
    var top = STICKER_SIZE
    var right = -1
    var bottom = -1
    for (y in 0 until STICKER_SIZE) for (x in 0 until STICKER_SIZE) {
        if ((pixels[y * STICKER_SIZE + x] ushr ALPHA_SHIFT) > TEXT_ALPHA_THRESHOLD) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    return if (right < left || bottom < top) null else RectF(left.toFloat(), top.toFloat(), right + 1f, bottom + 1f)
}

private const val ALPHA_SHIFT = 24
private const val TEXT_ALPHA_THRESHOLD = 16
