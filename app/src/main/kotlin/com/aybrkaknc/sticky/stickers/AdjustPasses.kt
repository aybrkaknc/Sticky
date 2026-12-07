package com.aybrkaknc.sticky.stickers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val TONE_STRENGTH = 0.35f
private const val VIGNETTE_MAX_ALPHA = 0.75f
private const val VIGNETTE_START = 0.55f
private const val AUTO_TARGET_MEAN = 0.46f
private const val AUTO_TARGET_SPREAD = 0.88f
private const val AUTO_SAMPLE = 96

/** Lifts dark areas ([shadows]) and brightens or recovers bright areas ([highlights]); both go from -100 to 100. */
fun Bitmap.toneMapped(highlights: Int, shadows: Int) {
    if (highlights == 0 && shadows == 0) return
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    val high = highlights / 100f * TONE_STRENGTH
    val low = shadows / 100f * TONE_STRENGTH
    for (index in pixels.indices) {
        val pixel = pixels[index]
        if (Color.alpha(pixel) == 0) continue
        val r = Color.red(pixel) / 255f
        val g = Color.green(pixel) / 255f
        val b = Color.blue(pixel) / 255f
        val luma = 0.299f * r + 0.587f * g + 0.114f * b
        val delta = high * luma * luma + low * (1f - luma) * (1f - luma)
        pixels[index] = Color.argb(
            Color.alpha(pixel),
            channel(r + delta),
            channel(g + delta),
            channel(b + delta)
        )
    }
    setPixels(pixels, 0, width, 0, 0, width, height)
}

/** Unsharp mask on the colour channels, [amount] from 0 to 100. Transparent neighbours count as the pixel itself. */
fun Bitmap.sharpened(amount: Int) {
    if (amount <= 0) return
    val w = width
    val h = height
    val source = IntArray(w * h)
    getPixels(source, 0, w, 0, 0, w, h)
    val out = source.copyOf()
    val gain = amount / 100f * 1.2f
    for (y in 0 until h) {
        for (x in 0 until w) {
            val center = source[y * w + x]
            if (Color.alpha(center) == 0) continue
            val up = neighbour(source, w, h, x, y - 1, center)
            val down = neighbour(source, w, h, x, y + 1, center)
            val left = neighbour(source, w, h, x - 1, y, center)
            val right = neighbour(source, w, h, x + 1, y, center)
            out[y * w + x] = Color.argb(
                Color.alpha(center),
                sharpChannel(Color.red(center), Color.red(up), Color.red(down), Color.red(left), Color.red(right), gain),
                sharpChannel(Color.green(center), Color.green(up), Color.green(down), Color.green(left), Color.green(right), gain),
                sharpChannel(Color.blue(center), Color.blue(up), Color.blue(down), Color.blue(left), Color.blue(right), gain)
            )
        }
    }
    setPixels(out, 0, w, 0, 0, w, h)
}

private fun neighbour(pixels: IntArray, w: Int, h: Int, x: Int, y: Int, fallback: Int): Int {
    if (x !in 0 until w || y !in 0 until h) return fallback
    val pixel = pixels[y * w + x]
    return if (Color.alpha(pixel) == 0) fallback else pixel
}

private fun sharpChannel(center: Int, up: Int, down: Int, left: Int, right: Int, gain: Float): Int {
    val blur = (up + down + left + right) / 4f
    return (center + (center - blur) * gain).roundToInt().coerceIn(0, 255)
}

private fun channel(value: Float) = (value * 255f).roundToInt().coerceIn(0, 255)

/** Darkens the edges of [area], only where the bitmap has colour, so a cut-out keeps its outline. [strength] is 0 to 100. */
fun Bitmap.vignetted(area: RectF, strength: Int) {
    if (strength <= 0) return
    val radius = hypot(area.width(), area.height()) / 2f
    val alpha = (VIGNETTE_MAX_ALPHA * strength / 100f * 255f).roundToInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            area.centerX(), area.centerY(), radius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
            floatArrayOf(0f, VIGNETTE_START, 1f),
            Shader.TileMode.CLAMP
        )
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    Canvas(this).drawRect(area, paint)
}

/** Values for the exposure, contrast and saturation sliders that even out a picture. */
class AutoAdjust(val exposure: Int, val contrast: Int, val saturation: Int)

/** Looks at the visible pixels of [this] and suggests slider values; a balanced picture gives all zeros. */
fun Bitmap.autoAdjust(): AutoAdjust {
    val small = Bitmap.createScaledBitmap(this, AUTO_SAMPLE, AUTO_SAMPLE, true)
    val pixels = IntArray(AUTO_SAMPLE * AUTO_SAMPLE)
    small.getPixels(pixels, 0, AUTO_SAMPLE, 0, 0, AUTO_SAMPLE, AUTO_SAMPLE)
    if (small !== this) small.recycle()
    val lumas = ArrayList<Float>(pixels.size)
    var saturationSum = 0f
    for (pixel in pixels) {
        if (Color.alpha(pixel) < 128) continue
        val r = Color.red(pixel) / 255f
        val g = Color.green(pixel) / 255f
        val b = Color.blue(pixel) / 255f
        lumas.add(0.299f * r + 0.587f * g + 0.114f * b)
        val top = max(r, max(g, b))
        saturationSum += if (top == 0f) 0f else (top - min(r, min(g, b))) / top
    }
    if (lumas.size < MIN_AUTO_PIXELS) return AutoAdjust(0, 0, 0)
    lumas.sort()
    val low = lumas[(lumas.size * 0.02f).toInt()]
    val high = lumas[(lumas.size * 0.98f).toInt().coerceAtMost(lumas.size - 1)]
    val mean = lumas.average().toFloat().coerceIn(0.05f, 0.95f)

    val spread = (high - low).coerceAtLeast(0.05f)
    val contrast = ((AUTO_TARGET_SPREAD / spread - 1f) * 100f).roundToInt().coerceIn(-30, 40)
    // Exposure is a gain of 2^(value / 100), so the value is the number of stops times 100.
    val exposure = (ln(AUTO_TARGET_MEAN / mean) / ln(2f) * 100f).roundToInt().coerceIn(-60, 60)
    val saturation = if (saturationSum / lumas.size < LOW_SATURATION) LOW_SATURATION_BOOST else 0
    return AutoAdjust(exposure.snapped(), contrast.snapped(), saturation)
}

private fun Int.snapped() = (this / 5f).roundToInt() * 5

private const val MIN_AUTO_PIXELS = 50
private const val LOW_SATURATION = 0.2f
private const val LOW_SATURATION_BOOST = 15
