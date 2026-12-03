package com.aybrkaknc.sticky.screens.sticker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.aybrkaknc.sticky.models.Sticker
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.WebpResult
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.stickers.background.removeBackground
import com.aybrkaknc.sticky.stickers.decorate
import com.aybrkaknc.sticky.util.useAsInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val MAX_SOURCE_PIXELS = 2048
private const val HISTORY_LIMIT = 12

private class Snapshot(val settings: EditSettings, val cutout: Cutout?)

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
    var tab by mutableStateOf(MainTab.TOOLS)
    var paramIndex by mutableIntStateOf(0)
    var popup by mutableStateOf<ParamPopup?>(null)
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
    var removing by mutableStateOf(false)
        private set
    var undoCount by mutableIntStateOf(0)
        private set
    var redoCount by mutableIntStateOf(0)
        private set

    // Brush settings are tool state, not part of the sticker, so they are not undoable.
    var brushErase by mutableStateOf(true)
    var brushRadius by mutableFloatStateOf(36f)

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var pending: Snapshot? = null

    // While a tool is open nothing is recorded: the snapshot taken on open becomes the single
    // history entry when the tool is applied, or is restored when it is cancelled.
    private var session: Snapshot? = null
    private val strokeUndo = ArrayDeque<Cutout?>()

    /** The cut-out, if it still matches the current crop. */
    val validCutout get() = cutout?.takeIf { it.crop == settings.crop }
    val backgroundStale get() = cutout != null && validCutout == null

    val tools get() = if (source == Source.TEXT) {
        Tool.entries - listOf(Tool.CROP, Tool.BACKGROUND)
    } else Tool.entries

    val params get() = tool?.let { paramsFor(it, source) }.orEmpty()

    val hasEmoji get() = settings.emojis.isNotEmpty()

    // History
    private fun snapshot() = Snapshot(settings, cutout)

    private fun restore(snapshot: Snapshot) {
        settings = snapshot.settings
        cutout = snapshot.cutout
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
        session = snapshot()
        strokeUndo.clear()
        strokeCount = 0
        paramIndex = 0
        tool = value
    }

    fun applyTool() {
        val start = session ?: return
        if (start.settings != settings || start.cutout !== cutout) record(start)
        closeTool()
    }

    fun cancelTool() {
        session?.let { restore(it) }
        closeTool()
    }

    private fun closeTool() {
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

    fun applyLook(look: Look) = change {
        val deco = look.decoration
        it.copy(
            decoration = it.decoration.copy(
                filter = deco.filter,
                outlineWidth = deco.outlineWidth,
                outlineColor = deco.outlineColor,
                shadowBlur = deco.shadowBlur,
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
                Tool.OUTLINE -> it.copy(decoration = deco.copy(outlineWidth = 0))
                Tool.SHADOW -> it.copy(decoration = deco.copy(shadowBlur = 0))
                Tool.FILTER -> it.copy(decoration = deco.copy(filter = StickerFilter.ORIGINAL))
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
    suspend fun loadImage(context: Context, uri: Uri) {
        val bitmap = withContext(Dispatchers.IO) {
            with(context) {
                val orientation = uri.useAsInput("image/*") {
                    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
                uri.useAsInput("image/*") { BitmapFactory.decodeStream(it) }
                    ?.downscaled(MAX_SOURCE_PIXELS)
                    ?.oriented(orientation)
            }
        } ?: return
        reset(Source.IMAGE)
        original = bitmap
    }

    /** Opens an existing sticker (already 512 px) as the source; saving adds it to the pack as a new sticker. */
    fun loadSticker(bitmap: Bitmap) {
        reset(Source.IMAGE)
        original = bitmap
    }

    fun startText() {
        reset(Source.TEXT)
    }

    private fun reset(newSource: Source) {
        source = newSource
        tool = null
        tab = MainTab.TOOLS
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

    suspend fun save(context: Context, pack: StickerPack): Sticker? {
        commit()
        val image = withContext(Dispatchers.Default) { render() } ?: return null
        return with(context) {
            StickerRepository.insertSticker(pack = pack, image = image, emojis = settings.emojis)
        }.also { image.recycle() }
    }

    override fun onCleared() {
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
