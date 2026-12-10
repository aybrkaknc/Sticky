package com.aybrkaknc.sticky.screens.gif

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.screens.sticker.CropState
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.animated.AnimatedResult
import com.aybrkaknc.sticky.stickers.animated.ClipFrame
import com.aybrkaknc.sticky.stickers.animated.GifClip
import com.aybrkaknc.sticky.stickers.animated.GifEncoder
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.encodeAnimatedWebp
import com.aybrkaknc.sticky.stickers.animated.loadAnimated
import com.aybrkaknc.sticky.stickers.animated.loadPhotos
import com.aybrkaknc.sticky.stickers.animated.loadVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class GifTool { CROP, FRAMES, SPEED, TEXT, FILTER, ADJUST, QUALITY, RANGE }

/** Where the size check is: busy, finished with a result, or finished without anything that fits. */
sealed interface GifSize {
    data object Working : GifSize
    class Done(val edit: GifEdit, val result: AnimatedResult?) : GifSize
}

private const val PROXY_SIDE = 256
private const val ESTIMATE_DELAY_MS = 700L
private const val UNDO_LIMIT = 50
private const val LIVE_GAP_MS = 400L
const val GIF_MAX_EMOJIS = 3

class GifEditorViewModel(application: Application) : AndroidViewModel(application) {
    var clip by mutableStateOf<GifClip?>(null)
        private set
    var edit by mutableStateOf<GifEdit?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var failed by mutableStateOf(false)
        private set
    var tool by mutableStateOf<GifTool?>(null)
    var selected by mutableIntStateOf(0)
    var layer by mutableIntStateOf(-1)
    var shown by mutableIntStateOf(0)
    var playing by mutableStateOf(true)
    var emojis by mutableStateOf(emptyList<String>())
    var name by mutableStateOf("")
    var size by mutableStateOf<GifSize>(GifSize.Working)
        private set
    var dirty by mutableStateOf(false)
        private set
    var undoCount by mutableIntStateOf(0)
        private set
    var redoCount by mutableIntStateOf(0)
        private set

    private val undo = ArrayList<GifEdit>()
    private val redo = ArrayList<GifEdit>()
    private var liveOpen = false
    private var lastLive = 0L
    private var estimateJob: Job? = null
    private val proxies = HashMap<Int, ImageBitmap>()
    private var proxyKey: Triple<CropState, Decoration, List<Overlay>>? = null

    val ready get() = edit != null && clip != null

    /** Reads the picked files into the frame store. Runs once; later calls are ignored. */
    fun load(kind: GifSourceKind, uris: List<Uri>, startMs: Long, endMs: Long, photoMs: Int) {
        if (loading || clip != null) return
        loading = true
        failed = false
        viewModelScope.launch {
            val context = getApplication<Application>()
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        GifSourceKind.ANIMATED -> loadAnimated(context, uris.first()) { progress = it }
                        GifSourceKind.VIDEO -> loadVideo(context, uris.first(), startMs, endMs) { progress = it }
                        GifSourceKind.PHOTOS -> loadPhotos(context, uris, photoMs) { progress = it }
                    }
                }.getOrNull()
            }
            loading = false
            if (loaded == null) {
                failed = true
                return@launch
            }
            clip = loaded
            edit = GifEdit(loaded.frames)
            scheduleEstimate()
        }
    }

    /** Swaps the frames for a new range of the same video; crop, look, speed and size limits stay. */
    fun reload(uri: Uri, startMs: Long, endMs: Long) {
        val current = edit ?: return
        if (loading) return
        loading = true
        viewModelScope.launch {
            val context = getApplication<Application>()
            val loaded = withContext(Dispatchers.IO) {
                runCatching { loadVideo(context, uri, startMs, endMs) { progress = it } }.getOrNull()
            }
            loading = false
            if (loaded == null) {
                android.widget.Toast.makeText(context, com.aybrkaknc.sticky.R.string.gif_video_failed, android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            estimateJob?.cancel()
            clip?.store?.clear()
            clip = loaded
            edit = current.copy(frames = loaded.frames, trimStart = 0, trimEnd = loaded.frames.lastIndex)
            undo.clear()
            redo.clear()
            syncCounts()
            proxies.clear()
            proxyKey = null
            selected = 0
            dirty = true
            scheduleEstimate()
        }
    }

    /** Applies [block] to the edit. Live changes (slider drags) share one undo step until [endLive]. */
    fun change(live: Boolean = false, block: (GifEdit) -> GifEdit) {
        val current = edit ?: return
        val next = block(current)
        if (next == current) return
        val now = System.currentTimeMillis()
        if (live && liveOpen && now - lastLive > LIVE_GAP_MS) liveOpen = false
        if (live) lastLive = now
        if (!live || !liveOpen) {
            undo.add(current)
            if (undo.size > UNDO_LIMIT) undo.removeAt(0)
            redo.clear()
        }
        liveOpen = live
        edit = next
        selected = selected.coerceIn(0, next.frames.lastIndex)
        syncCounts()
        dirty = true
        scheduleEstimate()
    }

    fun endLive() {
        liveOpen = false
    }

    fun undo() {
        val current = edit ?: return
        val previous = undo.removeLastOrNull() ?: return
        redo.add(current)
        apply(previous)
    }

    fun redo() {
        val current = edit ?: return
        val next = redo.removeLastOrNull() ?: return
        undo.add(current)
        apply(next)
    }

    private fun apply(next: GifEdit) {
        liveOpen = false
        edit = next
        selected = selected.coerceIn(0, next.frames.lastIndex)
        syncCounts()
        scheduleEstimate()
    }

    private fun syncCounts() {
        undoCount = undo.size
        redoCount = redo.size
    }

    /** The frame as it looks with every edit, small and cached while the clip plays. */
    suspend fun proxy(frame: ClipFrame): ImageBitmap? {
        val current = edit ?: return null
        val store = clip?.store ?: return null
        val key = Triple(current.crop, current.decoration, current.overlays)
        if (key != proxyKey) {
            proxies.clear()
            proxyKey = key
        }
        proxies[frame.id]?.let { return it }
        val image = withContext(Dispatchers.Default) { renderEdited(store, frame, current, PROXY_SIDE).asImageBitmap() }
        if (proxyKey == key) proxies[frame.id] = image
        return image
    }

    /** One frame at full quality, for the paused picture. */
    suspend fun full(frame: ClipFrame): ImageBitmap? {
        val current = edit ?: return null
        val store = clip?.store ?: return null
        return withContext(Dispatchers.Default) { renderEdited(store, frame, current).asImageBitmap() }
    }

    fun thumbnail(frame: ClipFrame, side: Int): ImageBitmap? {
        val store = clip?.store ?: return null
        val source = store.bitmap(frame.id)
        val scale = side.toFloat() / minOf(source.width, source.height)
        val scaled = android.graphics.Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== source) source.recycle()
        return scaled.asImageBitmap()
    }

    /** Re-encodes in the background once edits pause, so the size counter and Save use a real result. */
    private fun scheduleEstimate() {
        val current = edit ?: return
        val store = clip?.store ?: return
        estimateJob?.cancel()
        size = GifSize.Working
        estimateJob = viewModelScope.launch {
            delay(ESTIMATE_DELAY_MS)
            val context = getApplication<Application>()
            val dir = File(context.cacheDir, "gif_render/${UUID.randomUUID()}")
            val result = withContext(Dispatchers.Default) {
                val frames = RenderedFrames.create(store, current, dir)
                try {
                    encodeAnimatedWebp(frames, minStep = current.minStep, maxSide = current.maxSide)
                } finally {
                    frames.release()
                }
            }
            size = GifSize.Done(current, result)
        }
    }

    /** The encoded sticker for the current edit; reuses the background result when it is still valid. */
    suspend fun encoded(): AnimatedResult? {
        val current = edit ?: return null
        (size as? GifSize.Done)?.takeIf { it.edit == current }?.let { return it.result }
        estimateJob?.cancel()
        val store = clip?.store ?: return null
        val context = getApplication<Application>()
        val dir = File(context.cacheDir, "gif_render/${UUID.randomUUID()}")
        return withContext(Dispatchers.Default) {
            val frames = RenderedFrames.create(store, current, dir)
            try {
                encodeAnimatedWebp(frames, minStep = current.minStep, maxSide = current.maxSide).also { size = GifSize.Done(current, it) }
            } finally {
                frames.release()
            }
        }
    }

    /** The current edit as a GIF file; frames are rendered at the sticker size. */
    suspend fun gifBytes(): ByteArray? {
        val current = edit ?: return null
        val store = clip?.store ?: return null
        val context = getApplication<Application>()
        val dir = File(context.cacheDir, "gif_render/${UUID.randomUUID()}")
        return withContext(Dispatchers.Default) {
            val frames = RenderedFrames.create(store, current, dir)
            try {
                GifEncoder.encode(frames, com.aybrkaknc.sticky.stickers.STICKER_SIZE)
            } finally {
                frames.release()
            }
        }
    }

    /** Saves into the library; with [mediaId] the picture being edited is replaced. */
    suspend fun save(mediaId: Long): Media? {
        val result = encoded() ?: return null
        return with(getApplication<Application>()) {
            if (mediaId > 0) StickerRepository.replaceMedia(mediaId, result.bytes, emojis, animated = true)
            else StickerRepository.insertAnimatedSticker(result.bytes, emojis, name.trim())
        }
    }

    override fun onCleared() {
        estimateJob?.cancel()
        clip?.store?.clear()
        File(getApplication<Application>().cacheDir, "gif_render").deleteRecursively()
    }
}
