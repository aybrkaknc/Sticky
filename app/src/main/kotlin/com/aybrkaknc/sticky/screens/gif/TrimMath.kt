package com.aybrkaknc.sticky.screens.gif

internal const val MIN_RANGE_MS = 500f

internal typealias MsRange = ClosedFloatingPointRange<Float>

/** Moves only the start; the length stays between [MIN_RANGE_MS] and [maxLength]. */
internal fun MsRange.withStart(start: Float, maxLength: Float): MsRange {
    val end = endInclusive
    return start.coerceIn(maxOf(0f, end - maxLength), maxOf(0f, end - MIN_RANGE_MS))..end
}

/** Moves only the end; the length stays between [MIN_RANGE_MS] and [maxLength], and it stops at [total]. */
internal fun MsRange.withEnd(end: Float, total: Float, maxLength: Float): MsRange {
    val high = minOf(total, start + maxLength)
    return start..end.coerceIn(minOf(start + MIN_RANGE_MS, high), high)
}

/** Slides the whole window by [delta] without leaving 0..[total]. */
internal fun MsRange.moved(delta: Float, total: Float): MsRange {
    val length = endInclusive - start
    val s = (start + delta).coerceIn(0f, maxOf(0f, total - length))
    return s..(s + length)
}

/** Puts the start at [pos] and pulls or pushes the end so the length stays valid. */
internal fun MsRange.startAt(pos: Float, total: Float, maxLength: Float): MsRange {
    val s = pos.coerceIn(0f, maxOf(0f, total - MIN_RANGE_MS))
    var e = endInclusive
    if (e - s > maxLength) e = s + maxLength
    if (e - s < MIN_RANGE_MS) e = minOf(total, s + MIN_RANGE_MS)
    return s..e
}

/** Puts the end at [pos] and pulls or pushes the start so the length stays valid. */
internal fun MsRange.endAt(pos: Float, total: Float, maxLength: Float): MsRange {
    val e = pos.coerceIn(minOf(MIN_RANGE_MS, total), total)
    var s = start
    if (e - s > maxLength) s = e - maxLength
    if (e - s < MIN_RANGE_MS) s = maxOf(0f, e - MIN_RANGE_MS)
    return s..e
}
