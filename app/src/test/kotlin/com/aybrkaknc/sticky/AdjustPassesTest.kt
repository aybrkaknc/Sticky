package com.aybrkaknc.sticky

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.autoAdjust
import com.aybrkaknc.sticky.stickers.sharpened
import com.aybrkaknc.sticky.stickers.toneMapped
import com.aybrkaknc.sticky.stickers.vignetted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdjustPassesTest {
    private fun flat(gray: Int, size: Int = 64) =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(gray, gray, gray)) }

    @Test
    fun shadowsLiftDarkPixelsMoreThanBrightOnes() {
        val dark = flat(30).apply { toneMapped(highlights = 0, shadows = 100) }
        val bright = flat(230).apply { toneMapped(highlights = 0, shadows = 100) }
        assertTrue(Color.red(dark.getPixel(1, 1)) > 30 + 10)
        assertTrue(Color.red(bright.getPixel(1, 1)) - 230 < 5)
    }

    @Test
    fun negativeHighlightsRecoverBrightPixels() {
        val bright = flat(230).apply { toneMapped(highlights = -100, shadows = 0) }
        assertTrue(Color.red(bright.getPixel(1, 1)) < 230 - 10)
    }

    @Test
    fun toneMapKeepsTransparentPixelsTransparent() {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.toneMapped(highlights = 100, shadows = 100)
        assertEquals(0, Color.alpha(bitmap.getPixel(2, 2)))
    }

    @Test
    fun sharpeningStrengthensAnEdge() {
        val bitmap = flat(100).apply {
            for (y in 0 until 64) for (x in 32 until 64) setPixel(x, y, Color.rgb(160, 160, 160))
        }
        bitmap.sharpened(100)
        assertTrue(Color.red(bitmap.getPixel(31, 32)) < 100)
        assertTrue(Color.red(bitmap.getPixel(32, 32)) > 160)
        assertEquals(100, Color.red(bitmap.getPixel(5, 32)))
    }

    @Test
    fun vignetteDarkensCornersAndSparesCentre() {
        val bitmap = flat(200, size = 100)
        bitmap.vignetted(RectF(0f, 0f, 100f, 100f), strength = 100)
        assertTrue(Color.red(bitmap.getPixel(1, 1)) < 150)
        assertEquals(200, Color.red(bitmap.getPixel(50, 50)))
    }

    @Test
    fun vignetteDoesNotPaintOverTransparentAreas() {
        val bitmap = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888)
        bitmap.vignetted(RectF(0f, 0f, 50f, 50f), strength = 100)
        assertEquals(0, Color.alpha(bitmap.getPixel(1, 1)))
    }

    @Test
    fun autoAdjustBrightensDarkPicturesAndDarkensBrightOnes() {
        assertTrue(flat(40).autoAdjust().exposure > 0)
        assertTrue(flat(220).autoAdjust().exposure < 0)
    }

    @Test
    fun autoAdjustLeavesNothingToDoForABalancedPicture() {
        val balanced = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            for (y in 0 until 64) for (x in 0 until 64) setPixel(x, y, Color.rgb(x * 4, y * 4, 128))
        }
        val result = balanced.autoAdjust()
        assertTrue(kotlin.math.abs(result.exposure) <= 25)
    }

    @Test
    fun autoAdjustIgnoresAnEmptyPicture() {
        val result = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).autoAdjust()
        assertEquals(0, result.exposure)
        assertEquals(0, result.contrast)
    }

    @Test
    fun everyAdjustSliderCountsAsAnAdjustment() {
        assertFalse(Decoration().adjusted)
        listOf(
            Decoration(exposure = 5), Decoration(highlights = 5), Decoration(shadows = 5), Decoration(tint = 5),
            Decoration(fade = 5), Decoration(sharpness = 5), Decoration(vignette = 5)
        ).forEach { assertTrue(it.adjusted) }
    }

    @Test
    fun withoutAdjustmentsClearsEverySlider() {
        val busy = Decoration(
            brightness = 1, contrast = 2, saturation = 3, warmth = 4, exposure = 5, highlights = 6,
            shadows = 7, tint = 8, fade = 9, sharpness = 10, vignette = 11, outlineWidth = 6f
        )
        val cleared = busy.withoutAdjustments()
        assertFalse(cleared.adjusted)
        assertEquals(6f, cleared.outlineWidth)
    }
}
