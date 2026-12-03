package com.aybrkaknc.sticky.stickers

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

const val STICKER_MAX_BYTES = 100_000L
const val TRAY_MAX_BYTES = 50_000L

/** Result of [encodeWebp]: the bytes and the quality that was needed to fit the size limit. */
class WebpResult(val bytes: ByteArray, val quality: Int)

/**
 * Compresses to lossy WebP, lowering quality until the result fits [maxBytes]. WhatsApp silently
 * rejects stickers over 100 KB (trays over 50 KB), so the quality is the only thing we trade away.
 */
fun Bitmap.encodeWebp(maxBytes: Long = STICKER_MAX_BYTES): WebpResult {
    var quality = 95
    while (true) {
        val out = ByteArrayOutputStream()
        @Suppress("DEPRECATION") // WEBP_LOSSY needs API 30, minSdk is 24
        compress(Bitmap.CompressFormat.WEBP, quality, out)
        if (out.size() <= maxBytes || quality <= 10) return WebpResult(out.toByteArray(), quality)
        quality -= 10
    }
}
