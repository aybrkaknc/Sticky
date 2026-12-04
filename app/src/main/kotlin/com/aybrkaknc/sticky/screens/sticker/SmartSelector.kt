package com.aybrkaknc.sticky.screens.sticker

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.background.SamResult
import com.google.ai.edge.litert.Accelerator
import com.aybrkaknc.sticky.stickers.background.SamSegmenter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private const val MASK_SIDE = 256
private const val PREVIEW_SIDE = 512
private const val REFERENCE_SIDE = 1024f
private const val TOLERANCE_STEP = 0.2f
private const val NEUTRAL_TOLERANCE = 50
private const val MIN_SCORE = 0.2f
private const val MIN_COVERAGE = 0.002f
private const val SHADE_ALPHA = 140
private const val LINE_WIDTH = 2f
private const val FAR_OFF = -20f

enum class SmartSize { PART, OBJECT, WHOLE }

enum class SmartStatus { IDLE, PREPARING, READY, FAILED }

/** One tap: where it was, whether it adds to or takes from the selection, and the masks the model made for it. */
class SmartTap(val x: Float, val y: Float, val add: Boolean, val result: SamResult)

/**
 * State and math of the smart selection tool. Taps are decoded once; tolerance, softness, edge shift and the
 * size of the pick only re-combine the stored masks, so moving a slider never runs the model again.
 */
class SmartSelector {
    var status by mutableStateOf(SmartStatus.IDLE)
        private set
    var slow by mutableStateOf(false)
        private set
    val taps = mutableStateListOf<SmartTap>()
    var adding by mutableStateOf(true)
    var size by mutableStateOf(SmartSize.OBJECT)
    var tolerance by mutableIntStateOf(NEUTRAL_TOLERANCE)
    var softness by mutableIntStateOf(4)
    var shift by mutableIntStateOf(0)
    var showResult by mutableStateOf(false)
    var advanced by mutableStateOf(false)

    /** The picture shown over the base while selecting: a shade outside the selection, or the finished cut-out. */
    var preview by mutableStateOf<Bitmap?>(null)
        private set

    /** A string resource to tell the user about, such as "nothing found here". Cleared once shown. */
    var notice by mutableStateOf<Int?>(null)

    private var segmenter: SamSegmenter? = null
    private var encodedFor: Bitmap? = null

    val hasSelection get() = taps.any { it.add }

    /** Loads the models and runs the encoder on [base]; later taps then only need the small decoder. */
    suspend fun prepare(context: Context, base: Bitmap) {
        if (status == SmartStatus.READY && encodedFor === base) return
        status = SmartStatus.PREPARING
        val ok = withContext(Dispatchers.Default) { start(context, base) }
        status = if (ok) SmartStatus.READY else SmartStatus.FAILED
        if (!ok) notice = R.string.smart_failed
    }

    /** Tries the GPU first and, when it gives invalid numbers, the CPU, which is slower but always correct. */
    private fun start(context: Context, base: Bitmap): Boolean {
        // A GPU that gave invalid numbers once will do it again, so later pictures skip straight to the CPU.
        for (accelerator in if (gpuBroken) listOf(Accelerator.CPU) else listOf(Accelerator.GPU, Accelerator.CPU)) {
            segmenter?.close()
            segmenter = null
            val ready = runCatching {
                val model = SamSegmenter(context, accelerator).also { segmenter = it }
                model.encode(base)
                model.selfTest()
                encodedFor = base
                slow = accelerator == Accelerator.CPU || model.encodeMillis > SLOW_MILLIS
            }.onFailure {
                Log.w("SmartSelector", "could not start on $accelerator", it)
                if (accelerator == Accelerator.GPU) gpuBroken = true
            }.isSuccess
            if (ready) return true
        }
        segmenter?.close()
        segmenter = null
        return false
    }

    /** Segments the object under ([x], [y]) as a fraction of the picture and adds it as a tap. */
    suspend fun tap(x: Float, y: Float, base: Bitmap) {
        val model = segmenter ?: return
        if (status != SmartStatus.READY) return
        val result = withContext(Dispatchers.Default) {
            runCatching { model.decode(x, y) }.onFailure { Log.e("SmartSelector", "decode failed", it) }.getOrNull()
        }
        if (result == null || result.scores.maxOrNull().let { it == null || it < MIN_SCORE }) {
            notice = R.string.smart_nothing
            return
        }
        val tap = SmartTap(x, y, adding, result)
        if (coverage(pick(tap)) < MIN_COVERAGE) {
            notice = R.string.smart_nothing
            return
        }
        taps.add(tap)
        refresh(base)
    }

    fun undo() {
        if (taps.isNotEmpty()) taps.removeAt(taps.lastIndex)
    }

    fun reset() {
        taps.clear()
        preview = null
    }

    fun restoreDefaults() {
        tolerance = NEUTRAL_TOLERANCE
        softness = 4
        shift = 0
    }

    /** Rebuilds [preview] from the stored taps and the current settings. */
    suspend fun refresh(base: Bitmap) {
        if (taps.isEmpty()) {
            preview = null
            return
        }
        val snapshot = taps.toList()
        val image = withContext(Dispatchers.Default) {
            val scale = min(PREVIEW_SIDE / base.width.toFloat(), PREVIEW_SIDE / base.height.toFloat())
            val width = max(1, (base.width * scale).toInt())
            val height = max(1, (base.height * scale).toInt())
            val mask = mask(snapshot, width, height, width / REFERENCE_SIDE)
            if (showResult) MaskOps.applied(Bitmap.createScaledBitmap(base, width, height, true), mask)
            else MaskOps.shade(mask, ACCENT, SHADE_ALPHA, LINE_WIDTH)
        }
        preview = image
    }

    /** The finished cut-out of [base]. Runs at the full size of the picture. */
    suspend fun cutOut(base: Bitmap): Bitmap? {
        val snapshot = taps.toList()
        if (snapshot.none { it.add }) return null
        return withContext(Dispatchers.Default) {
            MaskOps.applied(base, mask(snapshot, base.width, base.height, base.width / REFERENCE_SIDE))
        }
    }

    /** The selection as an alpha mask of [width] x [height]. [scale] turns pixel settings from a 1024 px picture. */
    private fun mask(list: List<SmartTap>, width: Int, height: Int, scale: Float): Bitmap {
        val combined = FloatArray(MASK_SIDE * MASK_SIDE) { FAR_OFF }
        for (tap in list) if (tap.add) merge(combined, pick(tap), true)
        val removed = FloatArray(MASK_SIDE * MASK_SIDE) { FAR_OFF }
        for (tap in list) if (!tap.add) merge(removed, pick(tap), true)
        for (index in combined.indices) combined[index] = min(combined[index], -removed[index])

        val threshold = (NEUTRAL_TOLERANCE - tolerance) * TOLERANCE_STEP
        var mask = MaskOps.fromLogits(combined, MASK_SIDE, threshold, width, height)
        val move = shift * scale
        mask = if (move >= 0) MaskOps.dilate(mask, move) else MaskOps.eroded(mask, -move)
        return MaskOps.blurred(mask, softness * scale)
    }

    private fun merge(into: FloatArray, from: FloatArray, bigger: Boolean) {
        for (index in into.indices) into[index] = if (bigger) max(into[index], from[index]) else min(into[index], from[index])
    }

    /** The candidate of [tap] that matches the chosen size: smallest, largest, or the one the model trusts most. */
    private fun pick(tap: SmartTap): FloatArray {
        val masks = tap.result.masks
        val areas = masks.map { coverage(it) }
        val index = when (size) {
            SmartSize.PART -> areas.indices.minBy { areas[it] }
            SmartSize.WHOLE -> areas.indices.maxBy { areas[it] }
            SmartSize.OBJECT -> tap.result.scores.indices.maxByOrNull { tap.result.scores[it] } ?: 0
        }
        return masks[index]
    }

    private fun coverage(mask: FloatArray) = mask.count { it > 0f } / mask.size.toFloat()

    fun close() {
        segmenter?.close()
        segmenter = null
        encodedFor = null
        status = SmartStatus.IDLE
        taps.clear()
        preview = null
    }

    private companion object {
        @Volatile var gpuBroken = false
        const val SLOW_MILLIS = 3_000L
        const val ACCENT = 0xFFFFB872.toInt()
    }
}
