package com.aybrkaknc.sticky.stickers.background

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.roundToInt
import org.tensorflow.lite.Interpreter

private const val INPUT_SIZE = 320
private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

/** Runs U-2-Net on a bitmap and returns it with the predicted foreground as alpha. */
class BackgroundRemover(modelFile: File) : AutoCloseable {
    private val interpreter = Interpreter(modelFile, Interpreter.Options().setNumThreads(4))
    private val input = ByteBuffer.allocateDirect(4 * 3 * INPUT_SIZE * INPUT_SIZE).order(ByteOrder.nativeOrder())
    private val output = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE).order(ByteOrder.nativeOrder())

    fun remove(source: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(source, INPUT_SIZE, INPUT_SIZE, true)
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        small.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        if (small !== source) small.recycle()

        val maxValue = pixels.maxOf { max(it shr 16 and 0xFF, max(it shr 8 and 0xFF, it and 0xFF)) }
            .coerceAtLeast(1).toFloat()

        input.rewind()
        for (channel in 0..2) {
            val shift = 16 - channel * 8
            for (pixel in pixels) {
                val value = (pixel shr shift and 0xFF) / maxValue
                input.putFloat((value - MEAN[channel]) / STD[channel])
            }
        }

        input.rewind()
        output.rewind()
        interpreter.run(input, output)
        output.rewind()

        val width = source.width
        val height = source.height
        val mask = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val maskPixels = IntArray(INPUT_SIZE * INPUT_SIZE) {
            (output.float.coerceIn(0f, 1f) * 255f).roundToInt() shl 24
        }
        mask.setPixels(maskPixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val scaledMask = Bitmap.createScaledBitmap(mask, width, height, true)
        mask.recycle()

        val sourcePixels = IntArray(width * height)
        source.getPixels(sourcePixels, 0, width, 0, 0, width, height)
        val scaledPixels = IntArray(width * height)
        scaledMask.getPixels(scaledPixels, 0, width, 0, 0, width, height)
        scaledMask.recycle()

        for (index in sourcePixels.indices) {
            sourcePixels[index] = (scaledPixels[index] and -0x1000000) or (sourcePixels[index] and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(sourcePixels, width, height, Bitmap.Config.ARGB_8888)
    }

    override fun close() = interpreter.close()
}

/** Removes the background of [this]. Returns the cutout at the same size, or null on failure. */
suspend fun Bitmap.removeBackground(context: Context): Bitmap? = withContext(Dispatchers.Default) {
    val model = BackgroundModel.file(context)
    if (!model.exists()) return@withContext null
    runCatching { BackgroundRemover(model).use { it.remove(this@removeBackground) } }.getOrNull()
}
