package com.aybrkaknc.sticky.stickers.background

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.TensorBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "SamSegmenter"
private const val MODEL_SIZE = 1024
private const val MASK_SIZE = 256
private const val MASK_COUNT = 3
private const val TOKEN = 256
private const val HALF_TOKEN = 128
private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

/** The three candidate masks of one tap, as logits on a 256 x 256 grid, with the model's own score for each. */
class SamResult(val masks: List<FloatArray>, val scores: FloatArray)

/**
 * SAM 2.1 Hiera-Tiny: the encoder runs once per picture, the decoder runs for every tap. Both run through the
 * LiteRT CompiledModel API on the GPU, with the runtime's own fallback to the CPU.
 */
class SamSegmenter(context: Context, val accelerator: Accelerator = Accelerator.GPU) : AutoCloseable {
    private val encoder = CompiledModel.create(SamModel.encoder(context).path, CompiledModel.Options(accelerator))
    private val decoder = CompiledModel.create(SamModel.decoder(context).path, CompiledModel.Options(accelerator))
    private val encoderInputs = encoder.createInputBuffers()
    private val encoderOutputs = encoder.createOutputBuffers()
    private val decoderInputs = decoder.createInputBuffers()
    private val decoderOutputs = decoder.createOutputBuffers()
    private val posMatrix = FloatArray(2 * HALF_TOKEN)
    private val positiveEmbedding = FloatArray(TOKEN)
    private val notAPoint = FloatArray(TOKEN)

    /** How long the last encoder and decoder runs took, for the log and for slow-device warnings. */
    var encodeMillis = 0L
        private set
    var decodeMillis = 0L
        private set

    init {
        val raw = context.assets.open("sam_prompt.bin").use { it.readBytes() }
        val floats = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        floats.get(posMatrix)
        floats.get(positiveEmbedding)
        floats.get(notAPoint)
    }

    /** Runs the encoder on [bitmap] and keeps its features for the decoder. */
    fun encode(bitmap: Bitmap) {
        val scaled = Bitmap.createScaledBitmap(bitmap, MODEL_SIZE, MODEL_SIZE, true)
        val pixels = IntArray(MODEL_SIZE * MODEL_SIZE)
        scaled.getPixels(pixels, 0, MODEL_SIZE, 0, 0, MODEL_SIZE, MODEL_SIZE)
        if (scaled !== bitmap) scaled.recycle()

        val plane = MODEL_SIZE * MODEL_SIZE
        val input = FloatArray(3 * plane)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            input[index] = ((pixel shr 16 and 0xFF) / 255f - MEAN[0]) / STD[0]
            input[plane + index] = ((pixel shr 8 and 0xFF) / 255f - MEAN[1]) / STD[1]
            input[2 * plane + index] = ((pixel and 0xFF) / 255f - MEAN[2]) / STD[2]
        }
        encoderInputs[0].writeFloat(input)
        val start = System.nanoTime()
        encoder.run(encoderInputs, encoderOutputs)
        // Reading the outputs waits for the GPU, so the time is taken after it.
        val outputs = encoderOutputs.map { it.readFloat() }
        encodeMillis = (System.nanoTime() - start) / NANOS_PER_MILLI
        Log.d(TAG, "encode on $accelerator took ${encodeMillis}ms")
        check(outputs.all { it.isFinite() }) { "encoder returned invalid numbers on $accelerator" }

        // Encoder outputs: image embeddings, feat_s1, feat_s0. Decoder inputs: embeddings, sparse, feat_s1, feat_s0.
        decoderInputs[0].writeFloat(outputs[0])
        decoderInputs[2].writeFloat(outputs[1])
        decoderInputs[3].writeFloat(outputs[2])
    }

    /** Some GPUs give NaN instead of numbers. One decode at the centre shows whether this device can be trusted. */
    fun selfTest() {
        val result = decode(0.5f, 0.5f)
        check(result.scores.isFinite() && result.masks.all { it.isFinite() }) { "decoder returned invalid numbers on $accelerator" }
    }

    /** Segments the object under the tap at ([x], [y]), both as 0..1 fractions of the encoded picture. */
    fun decode(x: Float, y: Float): SamResult {
        val cx = 2f * ((x * MODEL_SIZE + 0.5f) / MODEL_SIZE) - 1f
        val cy = 2f * ((y * MODEL_SIZE + 0.5f) / MODEL_SIZE) - 1f
        val sparse = FloatArray(2 * TOKEN)
        for (j in 0 until HALF_TOKEN) {
            val angle = (2.0 * PI * (cx * posMatrix[j] + cy * posMatrix[HALF_TOKEN + j])).toFloat()
            sparse[j] = sin(angle) + positiveEmbedding[j]
            sparse[HALF_TOKEN + j] = cos(angle) + positiveEmbedding[HALF_TOKEN + j]
        }
        notAPoint.copyInto(sparse, TOKEN)
        decoderInputs[1].writeFloat(sparse)

        val start = System.nanoTime()
        decoder.run(decoderInputs, decoderOutputs)

        var masks = FloatArray(0)
        var scores = FloatArray(0)
        for (buffer in decoderOutputs) {
            val values = buffer.readFloat()
            if (values.size == MASK_COUNT * MASK_SIZE * MASK_SIZE) masks = values else scores = values
        }
        Log.d(TAG, "decode on $accelerator took ${decodeMillis}ms")
        decodeMillis = (System.nanoTime() - start) / NANOS_PER_MILLI
        val plane = MASK_SIZE * MASK_SIZE
        return SamResult(List(MASK_COUNT) { masks.copyOfRange(it * plane, (it + 1) * plane) }, scores)
    }

    override fun close() {
        listOf(encoderInputs, encoderOutputs, decoderInputs, decoderOutputs).forEach { list ->
            list.forEach(TensorBuffer::close)
        }
        encoder.close()
        decoder.close()
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}

private fun FloatArray.isFinite() = all { it.isFinite() }
