package com.aybrkaknc.sticky.stickers.animated

import android.graphics.Bitmap
import java.io.File
import java.nio.ByteBuffer

/** Frames kept as raw ARGB files on disk, so a long clip does not fill the memory. */
class FrameStore(val dir: File, val width: Int, val height: Int) {
    init {
        dir.mkdirs()
    }

    private fun file(id: Int) = File(dir, "$id.raw")

    fun write(id: Int, pixels: IntArray) {
        val bytes = ByteBuffer.allocate(pixels.size * Int.SIZE_BYTES)
        bytes.asIntBuffer().put(pixels)
        file(id).writeBytes(bytes.array())
    }

    fun read(id: Int): IntArray {
        val pixels = IntArray(width * height)
        ByteBuffer.wrap(file(id).readBytes()).asIntBuffer().get(pixels)
        return pixels
    }

    fun bitmap(id: Int): Bitmap = Bitmap.createBitmap(read(id), width, height, Bitmap.Config.ARGB_8888)

    fun clear() {
        dir.deleteRecursively()
    }
}

/** One frame of the clip: [id] names its file in the [FrameStore]; duplicated frames share an id. */
data class ClipFrame(val id: Int, val durationMs: Int)

class GifClip(val store: FrameStore, val frames: List<ClipFrame>)

/** Limits of what gets imported. */
const val CLIP_MAX_FRAMES = 150
const val CLIP_MAX_SIDE = 512
