package com.aybrkaknc.sticky

import com.aybrkaknc.sticky.stickers.animated.stillToAnimated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StillAnimationTest {
    /** A lossless still WebP header for a 512 by 512 picture, followed by dummy pixel data. */
    private fun still(): ByteArray {
        val size = (512 - 1) or ((512 - 1) shl 14)
        val data = byteArrayOf(0x2F) + ByteArray(4) { (size shr (8 * it)).toByte() } + ByteArray(4)
        val body = "WEBPVP8L".toByteArray() + le(data.size) + data + ByteArray(data.size and 1)
        return "RIFF".toByteArray() + le(body.size) + body
    }

    private fun le(value: Int) = ByteArray(4) { (value shr (8 * it)).toByte() }

    private fun ByteArray.count(tag: String): Int =
        (0..size - 4).count { String(this, it, 4, Charsets.US_ASCII) == tag }

    @Test
    fun makesTwoFrameAnimation() {
        val out = stillToAnimated(still())

        assertEquals(out.size - 8, (0..3).sumOf { (out[4 + it].toInt() and 0xFF) shl (8 * it) })
        assertEquals("VP8X", String(out, 12, 4))
        assertTrue(out[20].toInt() and 0x02 != 0)
        assertEquals(1, out.count("ANIM"))
        assertEquals(2, out.count("ANMF"))
        assertEquals(2, out.count("VP8L"))
        // Canvas width minus one, 24 bits.
        assertEquals(511, (out[24].toInt() and 0xFF) or ((out[25].toInt() and 0xFF) shl 8))
    }
}
