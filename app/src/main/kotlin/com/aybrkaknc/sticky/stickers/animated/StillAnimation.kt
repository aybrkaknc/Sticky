package com.aybrkaknc.sticky.stickers.animated

import java.io.ByteArrayOutputStream

/** How long each of the two identical frames is shown. */
private const val STILL_FRAME_MS = 500
private const val HEADER_BYTES = 12
private const val CHUNK_HEADER_BYTES = 8
private const val FLAG_ANIMATION = 0x02
private const val FLAG_ALPHA = 0x10
private const val NO_BLEND = 0x02

private class Chunk(val type: String, val data: ByteArray)

/**
 * Turns a still WebP into an animated one that shows the same picture in two frames. WhatsApp does not allow
 * still and animated stickers in one pack, so a mixed pack sends its still stickers in this form. The picture
 * data is copied as it is, so nothing is re-encoded.
 */
fun stillToAnimated(still: ByteArray): ByteArray {
    val chunks = webpChunks(still)
    val picture = chunks.firstOrNull { it.type == "VP8 " || it.type == "VP8L" } ?: error("Not a still WebP")
    val alpha = chunks.firstOrNull { it.type == "ALPH" }
    val (width, height) = pictureSize(picture)

    val frame = ByteArrayOutputStream().apply {
        put24(0)
        put24(0)
        put24(width - 1)
        put24(height - 1)
        put24(STILL_FRAME_MS)
        write(NO_BLEND)
        alpha?.let { chunk(it.type, it.data) }
        chunk(picture.type, picture.data)
    }.toByteArray()

    val body = ByteArrayOutputStream().apply {
        write("WEBP".toByteArray(Charsets.US_ASCII))
        chunk("VP8X", ByteArrayOutputStream().apply {
            write(FLAG_ANIMATION or FLAG_ALPHA)
            put24(0)
            put24(width - 1)
            put24(height - 1)
        }.toByteArray())
        chunk("ANIM", ByteArray(6))
        chunk("ANMF", frame)
        chunk("ANMF", frame)
    }.toByteArray()

    return ByteArrayOutputStream().apply {
        write("RIFF".toByteArray(Charsets.US_ASCII))
        put32(body.size)
        write(body)
    }.toByteArray()
}

private fun webpChunks(bytes: ByteArray): List<Chunk> {
    require(bytes.size > HEADER_BYTES && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "Not a WebP file" }
    val chunks = ArrayList<Chunk>()
    var at = HEADER_BYTES
    while (at + CHUNK_HEADER_BYTES <= bytes.size) {
        val type = String(bytes, at, 4, Charsets.US_ASCII)
        val size = bytes.read(at + 4, 4)
        val start = at + CHUNK_HEADER_BYTES
        require(size >= 0 && start + size <= bytes.size) { "Broken WebP file" }
        chunks.add(Chunk(type, bytes.copyOfRange(start, start + size)))
        at = start + size + (size and 1)
    }
    return chunks
}

private fun pictureSize(picture: Chunk): Pair<Int, Int> {
    val data = picture.data
    return if (picture.type == "VP8L") {
        val bits = data.read(1, 4)
        (bits and 0x3FFF) + 1 to ((bits shr 14) and 0x3FFF) + 1
    } else {
        (data.read(6, 2) and 0x3FFF) to (data.read(8, 2) and 0x3FFF)
    }
}

private fun ByteArray.read(at: Int, count: Int): Int =
    (0 until count).fold(0) { value, i -> value or ((this[at + i].toInt() and 0xFF) shl (8 * i)) }

private fun ByteArrayOutputStream.put24(value: Int) = repeat(3) { write(value shr (8 * it)) }

private fun ByteArrayOutputStream.put32(value: Int) = repeat(4) { write(value shr (8 * it)) }

private fun ByteArrayOutputStream.chunk(type: String, data: ByteArray) {
    write(type.toByteArray(Charsets.US_ASCII))
    put32(data.size)
    write(data)
    if (data.size and 1 == 1) write(0)
}
