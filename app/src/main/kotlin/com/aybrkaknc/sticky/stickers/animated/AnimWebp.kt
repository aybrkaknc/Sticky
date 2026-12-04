package com.aybrkaknc.sticky.stickers.animated

/** JNI bridge to libwebp's animation encoder and decoder. Pixels are ARGB ints (non-premultiplied). */
internal object AnimWebp {
    init {
        System.loadLibrary("stickyanim")
    }

    @JvmStatic external fun encoderCreate(width: Int, height: Int, quality: Int, method: Int): Long

    @JvmStatic external fun encoderAdd(handle: Long, argb: IntArray, timestampMs: Int): Boolean

    @JvmStatic external fun encoderFinish(handle: Long, endTimestampMs: Int): ByteArray?

    @JvmStatic external fun encoderRelease(handle: Long)

    @JvmStatic external fun decoderCreate(bytes: ByteArray): Long

    /** Returns width, height, frame count. */
    @JvmStatic external fun decoderInfo(handle: Long): IntArray

    /** Fills [out] with the next canvas and returns the frame end timestamp in ms, or -1 when finished. */
    @JvmStatic external fun decoderNext(handle: Long, out: IntArray): Int

    @JvmStatic external fun decoderRelease(handle: Long)
}
