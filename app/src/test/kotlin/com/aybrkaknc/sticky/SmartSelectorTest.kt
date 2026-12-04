package com.aybrkaknc.sticky

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aybrkaknc.sticky.screens.sticker.MaskOps
import com.aybrkaknc.sticky.screens.sticker.SmartSelector
import com.aybrkaknc.sticky.screens.sticker.SmartSize
import com.aybrkaknc.sticky.screens.sticker.SmartTap
import com.aybrkaknc.sticky.stickers.background.SamResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmartSelectorTest {
    private val side = 256

    /** A model output with a disc of [radius] cells around ([cx], [cy]) at +10 and the rest at -10. */
    private fun disc(cx: Int, cy: Int, radius: Int): FloatArray = FloatArray(side * side) { index ->
        val x = index % side
        val y = index / side
        if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= radius * radius) 10f else -10f
    }

    private fun tap(add: Boolean, vararg masks: FloatArray, scores: FloatArray = floatArrayOf(0.5f, 0.9f, 0.7f)) =
        SmartTap(0.5f, 0.5f, add, SamResult(masks.toList(), scores))

    private fun base(size: Int = side) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }

    private fun SmartSelector.cut(size: Int = side): Bitmap? = runBlocking { cutOut(base(size)) }

    private fun Bitmap.opaque(x: Int, y: Int) = Color.alpha(getPixel(x, y)) > 128

    private fun Bitmap.opaqueCount(): Int {
        var count = 0
        for (y in 0 until height) for (x in 0 until width) if (opaque(x, y)) count++
        return count
    }

    private fun selector(vararg taps: SmartTap) = SmartSelector().apply {
        softness = 0
        taps.forEach { this.taps.add(it) }
    }

    @Test
    fun nothingSelectedGivesNoCutOut() {
        assertNull(selector().cut())
        assertFalse(selector().hasSelection)
    }

    @Test
    fun addedTapKeepsInsideAndRemovesOutside() {
        val selector = selector(tap(true, disc(128, 128, 40), disc(128, 128, 60), disc(128, 128, 90)))
        val result = selector.cut()
        assertNotNull(result)
        assertTrue(selector.hasSelection)
        assertTrue(result!!.opaque(128, 128))
        assertFalse(result.opaque(5, 5))
    }

    @Test
    fun twoAddedTapsMakeAUnion() {
        val left = disc(70, 128, 30)
        val right = disc(190, 128, 30)
        val result = selector(tap(true, left, left, left), tap(true, right, right, right)).cut()!!
        assertTrue(result.opaque(70, 128))
        assertTrue(result.opaque(190, 128))
        assertFalse(result.opaque(128, 128))
    }

    @Test
    fun subtractTapCutsAHoleOutOfTheSelection() {
        val whole = disc(128, 128, 90)
        val hole = disc(128, 128, 25)
        val result = selector(tap(true, whole, whole, whole), tap(false, hole, hole, hole)).cut()!!
        assertTrue(result.opaque(128, 60))
        assertFalse(result.opaque(128, 128))
    }

    @Test
    fun pickSizeChoosesSmallestOrLargestCandidate() {
        val small = disc(128, 128, 20)
        val medium = disc(128, 128, 50)
        val large = disc(128, 128, 90)
        val taps = tap(true, medium, small, large, scores = floatArrayOf(0.9f, 0.4f, 0.6f))
        val selector = selector(taps)

        selector.size = SmartSize.PART
        val part = selector.cut()!!.opaqueCount()
        selector.size = SmartSize.OBJECT
        val objectArea = selector.cut()!!.opaqueCount()
        selector.size = SmartSize.WHOLE
        val whole = selector.cut()!!.opaqueCount()

        assertTrue("part $part < object $objectArea", part < objectArea)
        assertTrue("object $objectArea < whole $whole", objectArea < whole)
    }

    @Test
    fun higherToleranceSelectsMoreAndLowerSelectsLess() {
        // Logits fall off with distance, so the threshold decides where the edge is.
        val ramp = FloatArray(side * side) { index ->
            val x = index % side - 128
            val y = index / side - 128
            10f - Math.sqrt((x * x + y * y).toDouble()).toFloat() * 0.2f
        }
        val selector = selector(tap(true, ramp, ramp, ramp))
        selector.tolerance = 20
        val tight = selector.cut()!!.opaqueCount()
        selector.tolerance = 50
        val normal = selector.cut()!!.opaqueCount()
        selector.tolerance = 90
        val loose = selector.cut()!!.opaqueCount()
        assertTrue("$tight < $normal", tight < normal)
        assertTrue("$normal < $loose", normal < loose)
    }

    @Test
    fun edgeShiftGrowsAndShrinksTheSelection() {
        val mask = disc(128, 128, 50)
        val selector = selector(tap(true, mask, mask, mask))
        val plain = selector.cut()!!.opaqueCount()
        selector.shift = 10
        val grown = selector.cut()!!.opaqueCount()
        selector.shift = -10
        val shrunk = selector.cut()!!.opaqueCount()
        assertTrue("$grown > $plain", grown > plain)
        assertTrue("$shrunk < $plain", shrunk < plain)
    }

    @Test
    fun softnessLeavesPartlyTransparentEdgePixels() {
        val mask = disc(128, 128, 50)
        val selector = selector(tap(true, mask, mask, mask))
        selector.softness = 12
        val soft = selector.cut()!!
        var partial = 0
        for (x in 0 until soft.width) {
            val alpha = Color.alpha(soft.getPixel(x, 128))
            if (alpha in 30..225) partial++
        }
        assertTrue("edge pixels $partial", partial >= 4)
    }

    @Test
    fun undoAndResetClearTaps() {
        val mask = disc(128, 128, 30)
        val selector = selector(tap(true, mask, mask, mask), tap(true, mask, mask, mask))
        selector.undo()
        assertEquals(1, selector.taps.size)
        selector.reset()
        assertEquals(0, selector.taps.size)
        assertFalse(selector.hasSelection)
    }

    @Test
    fun restoreDefaultsResetsTheSliders() {
        val selector = SmartSelector().apply {
            tolerance = 90
            softness = 20
            shift = -7
        }
        selector.restoreDefaults()
        assertEquals(50, selector.tolerance)
        assertEquals(4, selector.softness)
        assertEquals(0, selector.shift)
    }

    @Test
    fun maskFromLogitsIsSmoothWhenScaledUp() {
        val mask = MaskOps.fromLogits(disc(128, 128, 40), side, 0f, 1024, 1024)
        assertEquals(1024, mask.width)
        assertTrue(mask.opaque(512, 512))
        assertFalse(mask.opaque(10, 10))
    }
}
