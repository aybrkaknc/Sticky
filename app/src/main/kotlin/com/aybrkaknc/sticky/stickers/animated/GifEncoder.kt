package com.aybrkaknc.sticky.stickers.animated

import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private const val PALETTE_SIZE = 256
private const val KEY_BITS = 5
private const val KEY_COUNT = 1 shl (KEY_BITS * 3)
private const val LZW_MIN_BITS = 8
private const val MAX_CODE = 4095
private const val HASH_SIZE = 8209
private const val ALPHA_CUTOFF = 128

/** Writes a looping GIF89a with a per-frame palette (index 0 is transparent) and Floyd-Steinberg dithering. */
object GifEncoder {
    fun encode(source: FrameSource, side: Int, dither: Boolean = true): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        out.writeShort(side)
        out.writeShort(side)
        out.write(0)
        out.write(0)
        out.write(0)
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        for ((index, duration) in mergedFrames(source, 1)) {
            writeFrame(out, source.pixels(index, side), side, (duration / 10f).roundToInt().coerceAtLeast(2), dither)
        }
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun writeFrame(out: ByteArrayOutputStream, pixels: IntArray, side: Int, delayCs: Int, dither: Boolean) {
        val palette = buildPalette(pixels)
        val indices = quantize(pixels, side, palette, dither)

        out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x09))
        out.writeShort(delayCs)
        out.write(0)
        out.write(0)

        out.write(0x2C)
        out.writeShort(0)
        out.writeShort(0)
        out.writeShort(side)
        out.writeShort(side)
        out.write(0x80 or 0x07)
        for (i in 0 until PALETTE_SIZE) {
            val color = palette[i]
            out.write((color shr 16) and 0xFF)
            out.write((color shr 8) and 0xFF)
            out.write(color and 0xFF)
        }
        out.write(LZW_MIN_BITS)
        val data = lzw(indices)
        var offset = 0
        while (offset < data.size) {
            val chunk = minOf(255, data.size - offset)
            out.write(chunk)
            out.write(data, offset, chunk)
            offset += chunk
        }
        out.write(0)
    }

    private fun key(color: Int): Int {
        val r = (color shr 16 and 0xFF) shr (8 - KEY_BITS)
        val g = (color shr 8 and 0xFF) shr (8 - KEY_BITS)
        val b = (color and 0xFF) shr (8 - KEY_BITS)
        return (r shl (KEY_BITS * 2)) or (g shl KEY_BITS) or b
    }

    private fun keyChannel(key: Int, channel: Int) = (key shr (KEY_BITS * (2 - channel))) and ((1 shl KEY_BITS) - 1)

    /** Median cut over a 15-bit colour histogram. Slot 0 stays free for transparency. */
    private fun buildPalette(pixels: IntArray): IntArray {
        val histogram = IntArray(KEY_COUNT)
        for (p in pixels) if ((p ushr 24) >= ALPHA_CUTOFF) histogram[key(p)]++
        val keys = (0 until KEY_COUNT).filter { histogram[it] > 0 }.toIntArray()
        val boxes = ArrayList<IntArray>()
        if (keys.isNotEmpty()) boxes.add(keys)
        while (boxes.size < PALETTE_SIZE - 1) {
            val box = boxes.filter { it.size > 1 }.maxByOrNull { b -> b.sumOf { histogram[it].toLong() } } ?: break
            boxes.remove(box)
            val channel = (0..2).maxBy { c ->
                val values = box.map { keyChannel(it, c) }
                values.max() - values.min()
            }
            val sorted = box.sortedBy { keyChannel(it, channel) }
            val half = sorted.sumOf { histogram[it].toLong() } / 2
            var running = 0L
            var cut = 1
            for ((i, k) in sorted.withIndex()) {
                running += histogram[k]
                if (running >= half) {
                    cut = (i + 1).coerceIn(1, sorted.size - 1)
                    break
                }
            }
            boxes.add(sorted.subList(0, cut).toIntArray())
            boxes.add(sorted.subList(cut, sorted.size).toIntArray())
        }
        val palette = IntArray(PALETTE_SIZE)
        boxes.forEachIndexed { i, box ->
            var weight = 0L
            val sum = LongArray(3)
            for (k in box) {
                val w = histogram[k].toLong()
                weight += w
                for (c in 0..2) sum[c] += keyChannel(k, c) * w
            }
            val scale = 255f / ((1 shl KEY_BITS) - 1)
            val rgb = IntArray(3) { c -> ((sum[c].toFloat() / weight) * scale).roundToInt().coerceIn(0, 255) }
            palette[i + 1] = (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
        }
        return palette
    }

    private fun quantize(pixels: IntArray, side: Int, palette: IntArray, dither: Boolean): ByteArray {
        val used = palette.indexOfLast { it != 0 }.coerceAtLeast(1)
        val cache = IntArray(KEY_COUNT) { -1 }
        fun nearest(r: Int, g: Int, b: Int): Int {
            val k = key((r shl 16) or (g shl 8) or b)
            if (cache[k] >= 0) return cache[k]
            var best = 1
            var bestDistance = Int.MAX_VALUE
            for (i in 1..used) {
                val c = palette[i]
                val dr = r - (c shr 16 and 0xFF)
                val dg = g - (c shr 8 and 0xFF)
                val db = b - (c and 0xFF)
                val d = dr * dr * 2 + dg * dg * 4 + db * db * 3
                if (d < bestDistance) {
                    bestDistance = d
                    best = i
                }
            }
            cache[k] = best
            return best
        }

        val result = ByteArray(pixels.size)
        var errorNext = FloatArray((side + 2) * 3)
        var errorCurrent = FloatArray((side + 2) * 3)
        for (y in 0 until side) {
            val swap = errorCurrent
            errorCurrent = errorNext
            errorNext = swap.also { it.fill(0f) }
            for (x in 0 until side) {
                val p = pixels[y * side + x]
                if ((p ushr 24) < ALPHA_CUTOFF) {
                    result[y * side + x] = 0
                    continue
                }
                val e = (x + 1) * 3
                var r = (p shr 16 and 0xFF).toFloat()
                var g = (p shr 8 and 0xFF).toFloat()
                var b = (p and 0xFF).toFloat()
                if (dither) {
                    r += errorCurrent[e]
                    g += errorCurrent[e + 1]
                    b += errorCurrent[e + 2]
                }
                val ri = r.roundToInt().coerceIn(0, 255)
                val gi = g.roundToInt().coerceIn(0, 255)
                val bi = b.roundToInt().coerceIn(0, 255)
                val index = nearest(ri, gi, bi)
                result[y * side + x] = index.toByte()
                if (dither) {
                    val c = palette[index]
                    val er = ri - (c shr 16 and 0xFF)
                    val eg = gi - (c shr 8 and 0xFF)
                    val eb = bi - (c and 0xFF)
                    spread(errorCurrent, e + 3, er, eg, eb, 7f / 16)
                    spread(errorNext, e - 3, er, eg, eb, 3f / 16)
                    spread(errorNext, e, er, eg, eb, 5f / 16)
                    spread(errorNext, e + 3, er, eg, eb, 1f / 16)
                }
            }
        }
        return result
    }

    private fun spread(target: FloatArray, at: Int, r: Int, g: Int, b: Int, weight: Float) {
        if (at < 0 || at + 2 >= target.size) return
        target[at] += r * weight
        target[at + 1] += g * weight
        target[at + 2] += b * weight
    }

    private fun lzw(indices: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val clear = 1 shl LZW_MIN_BITS
        val end = clear + 1
        var codeSize = LZW_MIN_BITS + 1
        var next = end + 1
        var bits = 0
        var bitCount = 0

        fun emit(code: Int) {
            bits = bits or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                out.write(bits and 0xFF)
                bits = bits ushr 8
                bitCount -= 8
            }
        }

        val hashKeys = IntArray(HASH_SIZE) { -1 }
        val hashCodes = IntArray(HASH_SIZE)

        fun resetTable() {
            hashKeys.fill(-1)
            codeSize = LZW_MIN_BITS + 1
            next = end + 1
        }

        emit(clear)
        var prefix = indices[0].toInt() and 0xFF
        for (i in 1 until indices.size) {
            val byte = indices[i].toInt() and 0xFF
            val key = (prefix shl 8) or byte
            var slot = (key * 31 + byte) % HASH_SIZE
            if (slot < 0) slot += HASH_SIZE
            var found = -1
            while (hashKeys[slot] != -1) {
                if (hashKeys[slot] == key) {
                    found = hashCodes[slot]
                    break
                }
                slot = (slot + 1) % HASH_SIZE
            }
            if (found >= 0) {
                prefix = found
                continue
            }
            emit(prefix)
            if (next <= MAX_CODE) {
                hashKeys[slot] = key
                hashCodes[slot] = next
                next++
                if (next > (1 shl codeSize) && codeSize < 12) codeSize++
            } else {
                emit(clear)
                resetTable()
            }
            prefix = byte
        }
        emit(prefix)
        emit(end)
        if (bitCount > 0) out.write(bits and 0xFF)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
    }
}
