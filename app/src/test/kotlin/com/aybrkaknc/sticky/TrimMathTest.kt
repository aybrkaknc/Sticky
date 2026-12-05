package com.aybrkaknc.sticky

import com.aybrkaknc.sticky.screens.gif.endAt
import com.aybrkaknc.sticky.screens.gif.moved
import com.aybrkaknc.sticky.screens.gif.startAt
import com.aybrkaknc.sticky.screens.gif.withEnd
import com.aybrkaknc.sticky.screens.gif.withStart
import org.junit.Assert.assertEquals
import org.junit.Test

class TrimMathTest {
    private val total = 60_000f
    private val max = 10_000f

    @Test
    fun startKeepsLengthWithinLimits() {
        val r = 20_000f..28_000f
        assertEquals(18_000f..28_000f, r.withStart(0f, max))
        assertEquals(27_500f..28_000f, r.withStart(40_000f, max))
        assertEquals(22_000f..28_000f, r.withStart(22_000f, max))
    }

    @Test
    fun endKeepsLengthWithinLimits() {
        val r = 20_000f..28_000f
        assertEquals(20_000f..30_000f, r.withEnd(50_000f, total, max))
        assertEquals(20_000f..20_500f, r.withEnd(0f, total, max))
        assertEquals(50_000f..60_000f, (50_000f..55_000f).withEnd(70_000f, total, max))
    }

    @Test
    fun moveStaysInsideVideo() {
        val r = 2_000f..8_000f
        assertEquals(0f..6_000f, r.moved(-5_000f, total))
        assertEquals(54_000f..60_000f, r.moved(90_000f, total))
    }

    @Test
    fun setStartPushesEnd() {
        val r = 2_000f..8_000f
        assertEquals(5_000f..8_000f, r.startAt(5_000f, total, max))
        assertEquals(30_000f..30_500f, (2_000f..2_600f).startAt(30_000f, total, max))
        assertEquals(5_000f..15_000f, (20_000f..28_000f).startAt(5_000f, total, max))
    }

    @Test
    fun setEndPullsStart() {
        val r = 2_000f..8_000f
        assertEquals(2_000f..6_000f, r.endAt(6_000f, total, max))
        assertEquals(10_000f..20_000f, r.endAt(20_000f, total, max))
        assertEquals(0f..500f, r.endAt(100f, total, max))
    }
}
