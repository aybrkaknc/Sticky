package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.min

/** Size of the frame render that auto crop scans. Small on purpose: only the bounds matter. */
const val AUTO_CROP_SIZE = 512

private const val ALPHA_SHIFT = 24
private const val OPAQUE_ALPHA = 8
private const val COLOR_DISTANCE = 24
private const val EDGE_FLAT_SHARE = 0.9f
private const val EDGE_SAMPLE_STEP = 2
private const val MIN_LINE_SHARE = 0.005f
private const val MIN_AREA_SHARE = 0.02f
private const val MARGIN_SHARE = 0.03f
private const val MIN_SIDE = 0.12f

/** Bounds of the pixels whose alpha is above [threshold], or null when there are none. */
fun Bitmap.alphaBounds(threshold: Int = OPAQUE_ALPHA): Rect? {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) for (x in 0 until width) {
        if ((pixels[y * width + x] ushr ALPHA_SHIFT) > threshold) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    return if (right < left || bottom < top) null else Rect(left, top, right + 1, bottom + 1)
}

/**
 * Bounds of what is left once a flat margin is removed. The margin is either transparent or one colour that
 * covers the whole edge of the picture. Returns null when the edge is not flat or the result is not trustworthy.
 */
fun Bitmap.contentBounds(): Rect? {
    val w = width
    val h = height
    val pixels = IntArray(w * h)
    getPixels(pixels, 0, w, 0, 0, w, h)

    val edge = ArrayList<Int>()
    for (x in 0 until w step EDGE_SAMPLE_STEP) {
        edge.add(pixels[x])
        edge.add(pixels[(h - 1) * w + x])
    }
    for (y in 0 until h step EDGE_SAMPLE_STEP) {
        edge.add(pixels[y * w])
        edge.add(pixels[y * w + w - 1])
    }

    val clear = edge.count { (it ushr ALPHA_SHIFT) <= OPAQUE_ALPHA }
    val isBackground: (Int) -> Boolean
    if (clear >= edge.size * EDGE_FLAT_SHARE) {
        isBackground = { (it ushr ALPHA_SHIFT) <= OPAQUE_ALPHA }
    } else {
        val solid = edge.filter { (it ushr ALPHA_SHIFT) > OPAQUE_ALPHA }
        if (solid.isEmpty()) return null
        val r = median(solid) { it shr 16 and 0xFF }
        val g = median(solid) { it shr 8 and 0xFF }
        val b = median(solid) { it and 0xFF }
        val near = { p: Int -> distanceSquared(p, r, g, b) <= COLOR_DISTANCE * COLOR_DISTANCE }
        if (edge.count { near(it) } < edge.size * EDGE_FLAT_SHARE) return null
        isBackground = { p -> (p ushr ALPHA_SHIFT) <= OPAQUE_ALPHA || near(p) }
    }

    val rows = IntArray(h)
    val cols = IntArray(w)
    for (y in 0 until h) for (x in 0 until w) {
        if (!isBackground(pixels[y * w + x])) {
            rows[y]++
            cols[x]++
        }
    }
    // A line needs a few content pixels, so a stray speck of noise does not stretch the box.
    val top = rows.indexOfFirst { it >= max(1, (w * MIN_LINE_SHARE).toInt()) }
    val bottom = rows.indexOfLast { it >= max(1, (w * MIN_LINE_SHARE).toInt()) }
    val left = cols.indexOfFirst { it >= max(1, (h * MIN_LINE_SHARE).toInt()) }
    val right = cols.indexOfLast { it >= max(1, (h * MIN_LINE_SHARE).toInt()) }
    if (top < 0 || left < 0) return null
    val box = Rect(left, top, right + 1, bottom + 1)
    if (box.width().toLong() * box.height() < w.toLong() * h * MIN_AREA_SHARE) return null
    return box
}

/**
 * The crop rectangle, as fractions of a square frame, that keeps [box] plus an equal margin on every side.
 * Returns null when the box already fills the frame, so there is nothing to trim.
 */
fun Rect.toCropFrame(frame: Int): FloatArray? {
    val f = frame.toFloat()
    val pad = MARGIN_SHARE
    var l = left / f - pad
    var t = top / f - pad
    var r = right / f + pad
    var b = bottom / f + pad
    l = l.coerceAtLeast(0f); t = t.coerceAtLeast(0f); r = r.coerceAtMost(1f); b = b.coerceAtMost(1f)
    if (r - l >= 1f - 1e-3f && b - t >= 1f - 1e-3f) return null
    val minW = MIN_SIDE
    if (r - l < minW) {
        val c = (l + r) / 2f
        l = (c - minW / 2f).coerceIn(0f, 1f - minW); r = l + minW
    }
    if (b - t < minW) {
        val c = (t + b) / 2f
        t = (c - minW / 2f).coerceIn(0f, 1f - minW); b = t + minW
    }
    return floatArrayOf(min(l, r), min(t, b), r, b)
}

private fun distanceSquared(pixel: Int, r: Int, g: Int, b: Int): Int {
    val dr = (pixel shr 16 and 0xFF) - r
    val dg = (pixel shr 8 and 0xFF) - g
    val db = (pixel and 0xFF) - b
    return dr * dr + dg * dg + db * db
}

private fun median(pixels: List<Int>, channel: (Int) -> Int): Int {
    val values = IntArray(pixels.size) { channel(pixels[it]) }
    values.sort()
    return values[values.size / 2]
}
