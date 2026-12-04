package com.aybrkaknc.sticky

import com.aybrkaknc.sticky.screens.gif.GifEdit
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MAX_MS
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MIN_SIDE
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_SIDE
import com.aybrkaknc.sticky.stickers.animated.AnimatedResult
import com.aybrkaknc.sticky.stickers.animated.ClipFrame
import com.aybrkaknc.sticky.stickers.animated.EncodeAttempt
import com.aybrkaknc.sticky.stickers.animated.FrameSource
import com.aybrkaknc.sticky.stickers.animated.GifEncoder
import com.aybrkaknc.sticky.stickers.animated.encodeAttempts
import com.aybrkaknc.sticky.stickers.animated.fitAttempts
import com.aybrkaknc.sticky.stickers.animated.mergedFrames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AnimatedWebpTest {
    private class Frames(val durations: List<Int>, val color: (Int) -> Int = { 0xFF000000.toInt() }) : FrameSource {
        override val count get() = durations.size
        override fun durationMs(index: Int) = durations[index]
        override fun pixels(index: Int, side: Int) = IntArray(side * side) { x -> color(index * 31 + x % side) }
    }

    private fun result(size: Int, attempt: EncodeAttempt) = AnimatedResult(ByteArray(size), attempt, 1, 100)

    @Test
    fun attemptsLowerQualityBeforeFrameRateBeforeResolution() {
        val attempts = encodeAttempts()
        assertEquals(EncodeAttempt(80, 1, ANIMATED_SIDE), attempts.first())
        assertEquals(EncodeAttempt(20, 3, ANIMATED_MIN_SIDE), attempts.last())
        val firstStepTwo = attempts.indexOfFirst { it.step == 2 }
        assertTrue(attempts.take(firstStepTwo).all { it.step == 1 && it.side == ANIMATED_SIDE })
        assertTrue(attempts.indexOfFirst { it.side < ANIMATED_SIDE } > attempts.indexOfLast { it.step == 3 && it.side == ANIMATED_SIDE })
    }

    @Test
    fun fitReturnsFirstResultUnderTheLimit() {
        val tried = mutableListOf<EncodeAttempt>()
        val found = fitAttempts(encodeAttempts(), maxBytes = 500) { attempt ->
            tried += attempt
            result(if (attempt.quality <= 50) 400 else 600, attempt)
        }
        assertEquals(50, found?.attempt?.quality)
        assertEquals(3, tried.size)
    }

    @Test
    fun fitSkipsAGroupThatCannotShrinkEnough() {
        val tried = mutableListOf<EncodeAttempt>()
        val found = fitAttempts(encodeAttempts(), maxBytes = 500) { attempt ->
            tried += attempt
            result(if (attempt.step >= 2) 400 else 5000, attempt)
        }
        assertEquals(2, found?.attempt?.step)
        assertEquals(1, tried.count { it.step == 1 })
    }

    @Test
    fun fitReturnsNullWhenNothingFits() {
        assertNull(fitAttempts(encodeAttempts(), maxBytes = 10) { result(1000, it) })
    }

    @Test
    fun mergedFramesKeepEveryStepAndAddTheDroppedTime() {
        val merged = mergedFrames(Frames(listOf(50, 50, 50, 50, 50)), step = 2)
        assertEquals(listOf(0 to 100, 2 to 100, 4 to 50), merged)
    }

    @Test
    fun mergedFramesStopAtTheWhatsappDurationLimit() {
        val merged = mergedFrames(Frames(List(30) { 1000 }), step = 1)
        assertEquals(ANIMATED_MAX_MS, merged.sumOf { it.second })
        assertEquals(10, merged.size)
    }

    @Test
    fun mergedFramesRaiseTooShortFrames() {
        assertEquals(listOf(0 to 8), mergedFrames(Frames(listOf(1)), step = 1))
    }

    @Test
    fun editWithFramesKeepsTheTrimRangeInsideTheList() {
        val frames = List(6) { ClipFrame(it, 100) }
        val edit = GifEdit(frames, trimStart = 1, trimEnd = 4)
        val smaller = edit.withFrames(frames.take(3))
        assertEquals(1, smaller.trimStart)
        assertEquals(2, smaller.trimEnd)
        assertEquals(edit, edit.withFrames(emptyList()))
    }

    @Test
    fun editDurationFollowsSpeed() {
        val edit = GifEdit(List(4) { ClipFrame(it, 100) }, speed = 2f)
        assertEquals(200, edit.totalMs)
    }

    @Test
    fun gifEncoderWritesAReadableLoopingFile() {
        val side = 64
        val source = Frames(listOf(100, 100, 100)) { seed ->
            0xFF000000.toInt() or ((seed * 37 and 0xFF) shl 16) or ((seed * 11 and 0xFF) shl 8) or (seed * 5 and 0xFF)
        }
        val bytes = GifEncoder.encode(source, side)
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B, bytes.last().toInt())
        assertNotNull(bytes)
        File(System.getProperty("java.io.tmpdir"), "sticky_test.gif").writeBytes(bytes)
    }

    @Test
    fun gifEncoderHandlesLargeNoisyFrames() {
        val random = kotlin.random.Random(7)
        val source = object : FrameSource {
            override val count = 2
            override fun durationMs(index: Int) = 80
            override fun pixels(index: Int, side: Int) = IntArray(side * side) { 0xFF000000.toInt() or random.nextInt(0xFFFFFF) }
        }
        val bytes = GifEncoder.encode(source, 512)
        File(System.getProperty("java.io.tmpdir"), "sticky_noise.gif").writeBytes(bytes)
    }
}
