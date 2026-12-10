package com.aybrkaknc.sticky.screens.sticker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.WebpResult
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.stickers.background.SamModel
import com.aybrkaknc.sticky.stickers.background.removeBackground
import com.aybrkaknc.sticky.stickers.autoAdjust
import com.aybrkaknc.sticky.stickers.decorate
import com.aybrkaknc.sticky.stickers.hasShadow
import com.aybrkaknc.sticky.stickers.textBounds
import com.aybrkaknc.sticky.util.useAsInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val MAX_SOURCE_PIXELS = 2048
private const val HISTORY_LIMIT = 30
private const val MIN_SOFTNESS = 0.03f
private const val PERCENT = 100f
private const val TEXT_LIMIT = 50f

private class Snapshot(val settings: EditSettings, val cutout: Cutout?, val original: Bitmap?)

/** The last value changed by dragging, shown over the canvas for a moment. */
class ParamPopup(val label: Int, val value: String, val id: Long)

/** The finished sticker and how it encodes, shared by the size chip and the save sheet. */
class PreviewInfo(val bitmap: Bitmap, val webp: WebpResult)

/**
 * Holds the sticker being edited. It lives in a ViewModel so that rotating the phone does not
 * throw away the photo and the work done on it. Every undoable change goes through [change];
 * brush strokes copy the cut-out first, so older snapshots keep their own untouched bitmap.
 */
@Suppress("TooManyFunctions")
class StickerEditorViewModel : ViewModel() {
    var source by mutableStateOf<Source?>(null)
        private set
    /** The tool being edited full screen, or null while browsing. */
    var tool by mutableStateOf<Tool?>(null)
        private set
    var paramIndex by mutableIntStateOf(0)
    var popup by mutableStateOf<ParamPopup?>(null)

    /** True while a finger moves up or down to pick another value, so the list of values shows over the picture. */
    var paramMenu by mutableStateOf(false)
    var gestureHintSeen by mutableStateOf(false)
    var comparing by mutableStateOf(false)
    var previewInfo by mutableStateOf<PreviewInfo?>(null)
    var strokeCount by mutableIntStateOf(0)
        private set
    var original by mutableStateOf<Bitmap?>(null)
        private set
    var settings by mutableStateOf(EditSettings())
        private set
    var cutout by mutableStateOf<Cutout?>(null)
        private set
    var cutoutVersion by mutableIntStateOf(0)
        private set
    var modelProgress by mutableStateOf<Float?>(null)

    /** The background tool's current mode, the model it is waiting to download, and the smart selection state. */
    var bgMode by mutableStateOf(BgMode.NONE)
    var bgNeed by mutableStateOf<BgNeed?>(null)
    var samProgress by mutableStateOf<Float?>(null)
    val smart = SmartSelector()
    private var manualCutout: Cutout? = null
    private var smartBase: Bitmap? = null
    private var smartBaseCrop: CropState? = null
    var removing by mutableStateOf(false)
        private set
    var undoCount by mutableIntStateOf(0)
        private set
    var redoCount by mutableIntStateOf(0)
        private set

    // Brush settings are tool state, not part of the sticker, so they are not undoable.
    var brushErase by mutableStateOf(true)
    var brushRadius by mutableFloatStateOf(36f)
    /** 0 is a hard edge; 1 blurs the stroke over its whole radius. */
    var brushSoftness by mutableFloatStateOf(0.25f)
    /** True while a brush slider is being dragged, so the canvas can show the brush size. */
    var brushAdjusting by mutableStateOf(false)

    /** Images waiting to be edited one after another, after "add and make another". */
    val queue = mutableStateListOf<Uri>()

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var pending: Snapshot? = null

    // While a tool is open nothing is recorded: the snapshot taken on open becomes the single
    // history entry when the tool is applied, or is restored when it is cancelled.
    private var session: Snapshot? = null
    private val strokeUndo = ArrayDeque<Cutout?>()

    /**
     * Whether the open tool has changed anything yet. Drives the Apply button. A cut-out that was only just started
     * for the brush, with no stroke on it, is not a change.
     */
    val toolChanged: Boolean
        get() {
            val start = session ?: return false
            val cutoutChanged = cutout !== start.cutout && !(cutout === manualCutout && strokeCount == 0)
            return start.settings != settings || cutoutChanged || start.original !== original || smart.hasSelection
        }

    /** Where the overlay text is in the 512 px sticker, so a touch on it can be told from a touch beside it. */
    var textRect by mutableStateOf<RectF?>(null)
        private set

    suspend fun refreshTextRect() {
        val deco = settings.decoration
        val rect = if (source == Source.IMAGE) withContext(Dispatchers.Default) { deco.textBounds() } else null
        textRect = rect
    }

    /** Moves the overlay text by a fraction of the sticker; the history entry waits for [commit]. */
    fun moveText(dx: Float, dy: Float) {
        val before = settings.decoration
        change(live = true) {
            it.copy(
                decoration = it.decoration.copy(
                    textX = (it.decoration.textX + dx * PERCENT).coerceIn(-TEXT_LIMIT, TEXT_LIMIT),
                    textY = (it.decoration.textY + dy * PERCENT).coerceIn(-TEXT_LIMIT, TEXT_LIMIT)
                )
            )
        }
        // Move the frame with the text now; the measured bounds catch up later and match.
        val after = settings.decoration
        textRect?.let {
            val shiftX = STICKER_SIZE * (after.textX - before.textX) / PERCENT
            val shiftY = STICKER_SIZE * (after.textY - before.textY) / PERCENT
            textRect = RectF(it).apply { offset(shiftX, shiftY) }
        }
    }

    /** The cut-out, if it still matches the current crop. */
    val validCutout get() = cutout?.takeIf { it.crop == settings.crop }
    val backgroundStale get() = cutout != null && validCutout == null

    val tools get() = if (source == Source.TEXT) {
        Tool.entries - listOf(Tool.CROP, Tool.BACKGROUND)
    } else Tool.entries

    val params get() = tool?.let { paramsFor(it, source) }.orEmpty()

    val hasEmoji get() = settings.emojis.isNotEmpty()

    // History
    private fun snapshot() = Snapshot(settings, cutout, original)

    private fun restore(snapshot: Snapshot) {
        settings = snapshot.settings
        cutout = snapshot.cutout
        original = snapshot.original
        cutoutVersion++
    }

    private fun syncCounts() {
        undoCount = undoStack.size
        redoCount = redoStack.size
    }

    private fun record(entry: Snapshot = snapshot()) {
        undoStack.addLast(entry)
        if (undoStack.size > HISTORY_LIMIT) undoStack.removeFirst()
        redoStack.clear()
        syncCounts()
    }

    /** Applies [transform]. While [live] (a slider drag, typing) the history entry waits for [commit]. */
    fun change(live: Boolean = false, transform: (EditSettings) -> EditSettings) {
        if (session == null && pending == null) pending = snapshot()
        settings = transform(settings)
        if (!live) commit()
    }

    fun commit() {
        pending?.let { record(it) }
        pending = null
    }

    fun undo() {
        if (session != null) return
        commit()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(snapshot())
        restore(previous)
        syncCounts()
    }

    fun redo() {
        if (session != null) return
        commit()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(snapshot())
        restore(next)
        syncCounts()
    }

    fun openTool(value: Tool) {
        commit()
        smart.reset()
        bgNeed = null
        bgMode = if (value == Tool.BACKGROUND && validCutout != null) BgMode.BRUSH else BgMode.NONE
        session = snapshot()
        if (value == Tool.CROP) bakeCutout()
        strokeUndo.clear()
        strokeCount = 0
        paramIndex = 0
        tool = value
        // An empty shadow shows nothing to adjust, so the tool opens with a soft drop shadow already in place.
        if (value == Tool.SHADOW && !settings.decoration.hasShadow) {
            settings = settings.copy(decoration = settings.decoration.copy(shadowBlur = 8, shadowOffsetY = 6, shadowOpacity = 60))
        }
    }

    /**
     * Makes the cut-out the picture itself, so cropping after a background removal keeps the removal and later
     * tools (auto crop, outline, shadow) see the transparent edges. The step is undone with the tool's own undo.
     */
    private fun bakeCutout() {
        val cut = validCutout ?: return
        original = cut.bitmap
        settings = settings.copy(crop = CropState())
        cutout = null
        manualCutout = null
        cutoutVersion++
    }

    fun applyTool() {
        val start = session ?: return
        if (start.settings != settings || start.cutout !== cutout || start.original !== original) record(start)
        closeTool()
    }

    fun cancelTool() {
        session?.let { restore(it) }
        closeTool()
    }

    /** Throws away what was done since the tool opened, but keeps the tool open. */
    fun resetTool() {
        val start = session ?: return
        restore(start)
        smart.reset()
        bgNeed = null
        bgMode = if (tool == Tool.BACKGROUND && validCutout != null) BgMode.BRUSH else BgMode.NONE
        strokeUndo.clear()
        strokeCount = 0
        popup = null
    }

    private fun closeTool() {
        paramMenu = false
        smart.reset()
        bgNeed = null
        bgMode = BgMode.NONE
        session = null
        tool = null
        strokeUndo.clear()
        strokeCount = 0
        popup = null
    }

    fun selectParam(index: Int) {
        paramIndex = index.coerceIn(0, (params.size - 1).coerceAtLeast(0))
    }

    fun showPopup(param: ToolParam, context: Context) {
        popup = ParamPopup(param.label, param.format(context, param.read(this)), System.nanoTime())
    }

    fun turnCrop() = change(live = true) { it.copy(crop = it.crop.copy(turns = (it.crop.turns + 1) % 4)) }

    fun flipCrop() = change(live = true) { it.copy(crop = it.crop.copy(mirror = !it.crop.mirror)) }

    /** Puts every Adjust slider back to zero. */
    fun resetAdjustments() = change(live = true) { it.copy(decoration = it.decoration.withoutAdjustments()) }

    /** Sets exposure, contrast and saturation from what the picture looks like. Other sliders are left alone. */
    suspend fun autoAdjust() {
        val picture = base() ?: return
        val suggestion = withContext(Dispatchers.Default) { picture.autoAdjust() }
        change(live = true) {
            it.copy(
                decoration = it.decoration.copy(
                    exposure = suggestion.exposure,
                    contrast = suggestion.contrast,
                    saturation = suggestion.saturation
                )
            )
        }
    }

    /**
     * Sets the crop rectangle to the subject plus an even margin. A flat or transparent margin is found by
     * scanning pixels; otherwise the background model finds the subject, when it is downloaded.
     */
    suspend fun autoCrop(context: Context): AutoCropResult {
        val source = original ?: return AutoCropResult.NOTHING
        val whole = settings.crop.copy(left = 0f, top = 0f, right = 1f, bottom = 1f, aspect = 0f)
        val frame = withContext(Dispatchers.Default) { source.cropped(whole, AUTO_CROP_SIZE) }
        var box = withContext(Dispatchers.Default) { frame.contentBounds() }
        if (box == null) {
            if (!BackgroundModel.isReady(context)) return AutoCropResult.NEEDS_MODEL
            removing = true
            try {
                box = frame.removeBackground(context)?.let { withContext(Dispatchers.Default) { it.alphaBounds() } }
            } finally {
                removing = false
            }
        }
        val rect = box?.toCropFrame(AUTO_CROP_SIZE) ?: return AutoCropResult.NOTHING
        change(live = true) {
            it.copy(crop = it.crop.copy(left = rect[0], top = rect[1], right = rect[2], bottom = rect[3], aspect = 0f))
        }
        return AutoCropResult.DONE
    }

    fun applyLook(look: Look) = change {
        val deco = look.decoration
        it.copy(
            decoration = it.decoration.copy(
                filter = deco.filter,
                filterStrength = deco.filterStrength,
                outlineWidth = deco.outlineWidth,
                outlineColor = deco.outlineColor,
                outlineInside = deco.outlineInside,
                shadowBlur = deco.shadowBlur,
                shadowOffsetX = deco.shadowOffsetX,
                shadowOffsetY = deco.shadowOffsetY,
                shadowOpacity = deco.shadowOpacity
            )
        )
    }

    fun removeEdit(target: Tool) {
        if (target == Tool.BACKGROUND) return discardCutout()
        change {
            val deco = it.decoration
            when (target) {
                Tool.CROP -> it.copy(crop = CropState())
                Tool.TEXT -> if (source == Source.TEXT) it.copy(text = it.text.copy(text = ""))
                else it.copy(decoration = deco.copy(text = ""))
                Tool.OUTLINE -> it.copy(decoration = deco.copy(outlineWidth = 0f))
                Tool.SHADOW -> it.copy(decoration = deco.copy(shadowBlur = 0, shadowOffsetX = 0, shadowOffsetY = 0))
                Tool.FILTER -> it.copy(decoration = deco.copy(filter = StickerFilter.ORIGINAL, filterStrength = 100))
                Tool.ADJUST -> it.copy(decoration = deco.withoutAdjustments())
                Tool.BACKGROUND -> it
            }
        }
    }

    fun resetEdits() {
        record()
        settings = settings.copy(crop = CropState(), decoration = Decoration())
        cutout = null
        cutoutVersion++
    }

    // Source
    suspend fun loadImage(context: Context, uri: Uri): Boolean {
        val bitmap = withContext(Dispatchers.IO) {
            with(context) {
                val orientation = uri.useAsInput("image/*") {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
                uri.useAsInput("image/*") { BitmapFactory.decodeStream(it) }
                    ?.downscaled(MAX_SOURCE_PIXELS)
                    ?.oriented(orientation)
            }
        } ?: return false
        reset(Source.IMAGE)
        original = bitmap
        return true
    }

    /** Opens an existing sticker (already 512 px) as the source; saving adds it to the pack as a new sticker. */
    fun loadSticker(bitmap: Bitmap) {
        reset(Source.IMAGE)
        original = bitmap.trimmedToContent()
    }

    fun startText() {
        reset(Source.TEXT)
    }

    /** Opens the next waiting image. Returns false when the queue is empty or the image cannot be read. */
    suspend fun loadNext(context: Context): Boolean {
        while (queue.isNotEmpty()) {
            val next = queue.removeAt(0)
            if (loadImage(context, next)) return true
        }
        return false
    }

    fun restoreDraft(draft: Draft) {
        reset(draft.source)
        original = draft.original
        settings = draft.settings
    }

    /** Back to the empty editor, used after "add and make another". */
    fun clear() {
        reset(Source.IMAGE)
        source = null
        previewInfo = null
    }

    private fun reset(newSource: Source) {
        source = newSource
        tool = null
        session = null
        original = null
        settings = EditSettings()
        cutout = null
        pending = null
        undoStack.clear()
        redoStack.clear()
        syncCounts()
        cutoutVersion++
    }

    // Background removal
    suspend fun downloadModel(context: Context): Boolean {
        modelProgress = 0f
        val ok = runCatching { BackgroundModel.download(context) { modelProgress = it } }.isSuccess
        modelProgress = null
        return ok
    }

    suspend fun downloadSam(context: Context): Boolean {
        samProgress = 0f
        val ok = runCatching { SamModel.download(context) { samProgress = it } }.isSuccess
        samProgress = null
        return ok
    }

    /** The picture the smart selection works on: the original through the current crop. */
    fun smartBase(): Bitmap? {
        val crop = settings.crop
        if (smartBase == null || smartBaseCrop != crop) {
            smartBase = original?.cropped(crop)
            smartBaseCrop = crop
        }
        return smartBase
    }

    /** Opens the smart selection: loads the models and runs the encoder once for this picture. */
    suspend fun startSmart(context: Context) {
        val base = smartBase() ?: return
        bgMode = BgMode.SMART
        smart.prepare(context, base)
    }

    suspend fun tapSmart(x: Float, y: Float) {
        val base = smartBase() ?: return
        smart.tap(x, y, base)
    }

    suspend fun refreshSmart() {
        val base = smartBase() ?: return
        smart.refresh(base)
    }

    /** Turns the smart selection into the cut-out. Does nothing when nothing is selected. */
    suspend fun commitSmart(): Boolean {
        val base = smartBase() ?: return false
        val result = smart.cutOut(base) ?: return false
        if (session == null) record()
        strokeUndo.clear()
        strokeCount = 0
        cutout = Cutout(result, base, settings.crop)
        cutoutVersion++
        smart.reset()
        return true
    }

    suspend fun removeBackground(context: Context): Boolean {
        val crop = settings.crop
        removing = true
        val cropped: Bitmap?
        val result: Bitmap?
        try {
            cropped = withContext(Dispatchers.Default) { original?.cropped(crop) }
            result = cropped?.removeBackground(context)
        } finally {
            removing = false
        }
        if (cropped != null && result != null) {
            if (session == null) record()
            strokeUndo.clear()
            strokeCount = 0
            cutout = Cutout(result, cropped, crop)
            cutoutVersion++
        }
        return result != null
    }

    /** Starts a cut-out that keeps everything, so the brush can erase by hand without the automatic removal. */
    fun startManualCutout(): Boolean {
        val crop = settings.crop
        val base = original?.cropped(crop) ?: return false
        if (session == null) record()
        strokeUndo.clear()
        strokeCount = 0
        cutout = Cutout(base.copy(Bitmap.Config.ARGB_8888, true), base, crop).also { manualCutout = it }
        cutoutVersion++
        return true
    }

    fun discardCutout() {
        if (cutout == null) return
        if (session == null) record()
        strokeUndo.clear()
        strokeCount = 0
        cutout = null
        cutoutVersion++
    }

    fun beginStroke() {
        val current = validCutout ?: return
        if (session == null) record() else {
            strokeUndo.addLast(cutout)
            strokeCount = strokeUndo.size
        }
        cutout = Cutout(current.bitmap.copy(Bitmap.Config.ARGB_8888, true), current.source, current.crop)
    }

    fun undoStroke() {
        val previous = strokeUndo.removeLastOrNull() ?: return
        cutout = previous
        strokeCount = strokeUndo.size
        cutoutVersion++
    }

    /** Draws a brush segment in bitmap pixels, erasing the cut-out or restoring the original pixels. */
    @Suppress("LongParameterList")
    fun brush(fromX: Float, fromY: Float, toX: Float, toY: Float, radius: Float, erase: Boolean) {
        val target = validCutout ?: return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = radius * 2
            if (brushSoftness > MIN_SOFTNESS) maskFilter = BlurMaskFilter(radius * brushSoftness, BlurMaskFilter.Blur.NORMAL)
            if (erase) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            else shader = BitmapShader(target.source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(target.bitmap).drawLine(fromX, fromY, toX, toY, paint)
        cutoutVersion++
    }

    // Output
    /** The sticker before outline, shadow, filter and overlay text. */
    fun base(): Bitmap? = when (source) {
        Source.TEXT -> settings.text.render()
        Source.IMAGE -> validCutout?.bitmap ?: original?.cropped(settings.crop)
        null -> null
    }

    fun render(): Bitmap? = base()?.decorate(decorationFor(settings.decoration))

    fun decorationFor(decoration: Decoration) = if (source == Source.TEXT) decoration.copy(text = "") else decoration

    /** Saves into the library; with [mediaId] the picture being edited is replaced. */
    /** Optional name for a new sticker; kept outside the settings so it is not part of undo. */
    var name by mutableStateOf("")

    suspend fun save(context: Context, mediaId: Long): Media? {
        commit()
        val image = withContext(Dispatchers.Default) { render() } ?: return null
        return with(context) {
            if (mediaId > 0) StickerRepository.replaceSticker(mediaId, image, settings.emojis)
            else StickerRepository.insertSticker(image, settings.emojis, name.trim())
        }.also { image.recycle() }
    }

    override fun onCleared() {
        smart.close()
        undoStack.clear()
        redoStack.clear()
        strokeUndo.clear()
    }
}

private fun Bitmap.downscaled(maxSide: Int): Bitmap {
    val largest = max(width, height)
    if (largest <= maxSide) return this
    val scale = maxSide / largest.toFloat()
    return Bitmap.createScaledBitmap(
        this,
        (width * scale).toInt().coerceAtLeast(1),
        (height * scale).toInt().coerceAtLeast(1),
        true
    ).also { recycle() }
}

private fun Bitmap.oriented(orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return this
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

/** Crops away the transparent border, so editing a saved sticker again does not shrink it every time. */
fun Bitmap.trimmedToContent(threshold: Int = 8): Bitmap {
    val box = alphaBounds(threshold) ?: return this
    if (box.width() == width && box.height() == height) return this
    return Bitmap.createBitmap(this, box.left, box.top, box.width(), box.height())
}


enum class AutoCropResult { DONE, NOTHING, NEEDS_MODEL }
