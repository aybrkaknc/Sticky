package com.aybrkaknc.sticky.stickers.animated

/** WhatsApp limits for animated stickers. */
const val ANIMATED_MAX_BYTES = 500_000
const val ANIMATED_MAX_MS = 10_000
const val ANIMATED_MIN_FRAME_MS = 8
const val ANIMATED_SIDE = 512
private const val ENCODER_METHOD = 4
const val ANIMATED_MIN_SIDE = 384

/** Supplies frames for encoding. [pixels] returns a square ARGB frame scaled to [side]. */
interface FrameSource {
    val count: Int
    fun durationMs(index: Int): Int
    fun pixels(index: Int, side: Int): IntArray
}

/** One try in the size-fitting search. [step] keeps every n-th frame, merging dropped durations. */
data class EncodeAttempt(val quality: Int, val step: Int, val side: Int)

class AnimatedResult(val bytes: ByteArray, val attempt: EncodeAttempt, val frames: Int, val durationMs: Int)

/** Order: quality first, then frame rate, then resolution. [minStep] and [maxSide] are the user's limits. */
fun encodeAttempts(minStep: Int = 1, maxSide: Int = ANIMATED_SIDE): List<EncodeAttempt> {
    val sides = listOf(ANIMATED_SIDE, 448, ANIMATED_MIN_SIDE).filter { it <= maxSide }.ifEmpty { listOf(ANIMATED_MIN_SIDE) }
    return buildList {
        for (side in sides) for (step in minStep.coerceIn(1, 3)..3) for (quality in listOf(80, 65, 50, 35, 20)) {
            add(EncodeAttempt(quality, step, side))
        }
    }
}

/** Share of its size a group of attempts is expected to keep at the lowest quality. */
private const val LOWEST_QUALITY_RATIO = 0.45f

/**
 * Returns the first result whose size fits [maxBytes], or null when nothing fits. When even the lowest quality of a
 * (side, step) group could not fit, the rest of that group is skipped.
 */
fun fitAttempts(
    attempts: List<EncodeAttempt>,
    maxBytes: Int = ANIMATED_MAX_BYTES,
    encode: (EncodeAttempt) -> AnimatedResult?
): AnimatedResult? {
    var skipped: Pair<Int, Int>? = null
    for (attempt in attempts) {
        if (skipped == attempt.side to attempt.step) continue
        val result = encode(attempt) ?: continue
        if (result.bytes.size <= maxBytes) return result
        if (result.bytes.size * LOWEST_QUALITY_RATIO > maxBytes) skipped = attempt.side to attempt.step
    }
    return null
}

/** Encodes [source] to an animated WebP. Returns null if even the smallest attempt exceeds [maxBytes]. */
fun encodeAnimatedWebp(
    source: FrameSource,
    maxBytes: Int = ANIMATED_MAX_BYTES,
    onProgress: (Float) -> Unit = {},
    minStep: Int = 1,
    maxSide: Int = ANIMATED_SIDE
): AnimatedResult? {
    val attempts = encodeAttempts(minStep, maxSide)
    var done = 0
    return fitAttempts(attempts, maxBytes) { attempt ->
        onProgress((done++).toFloat() / attempts.size)
        encodeOnce(source, attempt)
    }
}

internal fun encodeOnce(source: FrameSource, attempt: EncodeAttempt): AnimatedResult? {
    val kept = mergedFrames(source, attempt.step)
    if (kept.isEmpty()) return null
    val handle = AnimWebp.encoderCreate(attempt.side, attempt.side, attempt.quality, ENCODER_METHOD)
    if (handle == 0L) return null
    try {
        var timestamp = 0
        for ((index, duration) in kept) {
            if (!AnimWebp.encoderAdd(handle, source.pixels(index, attempt.side), timestamp)) return null
            timestamp += duration
        }
        val bytes = AnimWebp.encoderFinish(handle, timestamp) ?: return null
        return AnimatedResult(bytes, attempt, kept.size, timestamp)
    } finally {
        AnimWebp.encoderRelease(handle)
    }
}

/** Frame indices to keep with their merged durations. Total duration is capped to the WhatsApp limit. */
internal fun mergedFrames(source: FrameSource, step: Int): List<Pair<Int, Int>> {
    val out = ArrayList<Pair<Int, Int>>()
    var total = 0
    var index = 0
    while (index < source.count && total < ANIMATED_MAX_MS) {
        var duration = 0
        for (i in index until minOf(index + step, source.count)) duration += source.durationMs(i)
        duration = duration.coerceAtLeast(ANIMATED_MIN_FRAME_MS)
        if (total + duration > ANIMATED_MAX_MS) duration = ANIMATED_MAX_MS - total
        if (duration < ANIMATED_MIN_FRAME_MS) break
        out.add(index to duration)
        total += duration
        index += step
    }
    return out
}
