package com.aybrkaknc.sticky.screens.gif

import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.screens.EditorColors
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MAX_MS
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TICK_MS = 50L
private const val SEEK_BACK_MS = 100L
private const val NUDGE_MS = 100f
private const val TILE_DP = 64
private const val TIMELINE_DP = 76
private const val EDGE_PAD_DP = 28
private const val HANDLE_DP = 18
private const val ZONE_OUT_DP = 40
private const val ZONE_IN_DP = 8
private const val ZONE_WIDTH_DP = ZONE_OUT_DP + ZONE_IN_DP
private const val SCRUB_ZONE_DP = 32
private const val AUTO_MARGIN_DP = 36
private const val AUTO_SPEED_DP = 9f
private const val PINCH_STEP = 1.35f
private val ZOOM_LEVELS = listOf(4f, 8f, 16f, 32f, 64f, 128f)
private const val DEFAULT_ZOOM = 2

private enum class Grab { START, END, MOVE }

/**
 * Full-screen trimmer: the video on top, a scrolling frame timeline below. The window on the timeline is the
 * part that is kept (up to 10 s): drag its handles to resize it, drag inside to slide it, tap or drag the white
 * line to look around. "Full video" plays everything; "Selection" loops only the kept part.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun VideoRangePicker(
    source: String,
    durationMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (startMs: Long, endMs: Long) -> Unit,
    headers: Map<String, String> = emptyMap()
) {
    val context = LocalContext.current
    val total = durationMs.toFloat()
    val maxLength = ANIMATED_MAX_MS.toFloat()
    var range by remember(source) { mutableStateOf(0f..minOf(durationMs, ANIMATED_MAX_MS.toLong()).toFloat()) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var zoom by remember { mutableIntStateOf(DEFAULT_ZOOM) }
    var aspect by remember(source) { mutableFloatStateOf(16f / 9f) }
    var fullVideo by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(Grab.START) }

    val player = remember(source) {
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers)
        ExoPlayer.Builder(context, DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http))).build().apply {
            setMediaItem(MediaItem.fromUri(source))
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            repeatMode = Player.REPEAT_MODE_OFF
            // A paused player shows no picture until it is asked to go somewhere.
            addListener(object : Player.Listener {
                override fun onVideoSizeChanged(size: VideoSize) {
                    if (size.width > 0 && size.height > 0) aspect = size.width * size.pixelWidthHeightRatio / size.height
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && currentPosition == 0L && !isPlaying) seekTo(1)
                }
            })
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(muted, player) { player.volume = if (muted) 0f else 1f }

    fun seek(ms: Long) {
        val at = ms.coerceIn(0L, durationMs)
        player.seekTo(at)
        position = at
    }

    // A change of the window: pause and show where it points, unless the whole video is playing.
    fun changeRange(next: MsRange, handle: Grab) {
        range = next
        if (fullVideo && playing) return
        playing = false
        seek(if (handle == Grab.END) (next.endInclusive - SEEK_BACK_MS).coerceAtLeast(0f).toLong() else next.start.toLong())
    }

    LaunchedEffect(playing, fullVideo, if (fullVideo) null else range) {
        player.playWhenReady = playing
        if (!playing) return@LaunchedEffect
        if (fullVideo) {
            if (player.playbackState == Player.STATE_ENDED || player.currentPosition >= durationMs - TICK_MS) player.seekTo(0)
            while (isActive) {
                position = player.currentPosition
                if (player.playbackState == Player.STATE_ENDED) {
                    playing = false
                    break
                }
                delay(TICK_MS)
            }
        } else {
            val start = range.start.toLong()
            val end = range.endInclusive.toLong()
            if (player.currentPosition !in start until end) player.seekTo(start)
            while (isActive) {
                if (player.currentPosition >= end) player.seekTo(start)
                position = player.currentPosition
                delay(TICK_MS)
            }
        }
    }

    val frames = remember(source) { FrameLoader(context, source, headers, Dispatchers.IO.limitedParallelism(1)) }
    DisposableEffect(frames) { onDispose { frames.close() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                }
                Text(
                    text = stringResource(R.string.gif_range_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
                StickyTextButton(onClick = { onConfirm(range.start.toLong(), range.endInclusive.toLong()) }) {
                    Text(stringResource(R.string.gif_continue), style = MaterialTheme.typography.titleSmall)
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth().clickable { playing = !playing }
            ) {
                AndroidView(
                    factory = { SurfaceView(it).also(player::setVideoSurfaceView) },
                    modifier = Modifier.fillMaxSize().wrapContentSize().aspectRatio(aspect)
                )
                if (!playing) Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(50)).padding(12.dp)
                )
                IconButton(
                    onClick = { muted = !muted },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(40.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                ) {
                    Icon(
                        painter = painterResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume),
                        contentDescription = stringResource(if (muted) R.string.gif_unmute else R.string.gif_mute),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                ModeChip(stringResource(R.string.gif_range_selection), !fullVideo) { fullVideo = false }
                ModeChip(stringResource(R.string.gif_range_full), fullVideo) { fullVideo = true }
            }

            Text(
                text = stringResource(R.string.gif_range_value, range.start / 1000f, range.endInclusive / 1000f) +
                    "  ·  %.1f s".format((range.endInclusive - range.start) / 1000f),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
            )

            TrimTimeline(
                frames = frames,
                durationMs = durationMs,
                dpPerSec = ZOOM_LEVELS[zoom],
                range = range,
                positionMs = position,
                playing = playing,
                selected = selected,
                onSelect = { selected = it },
                onRange = ::changeRange,
                onSeek = ::seek,
                onZoomStep = { step -> zoom = (zoom + step).coerceIn(0, ZOOM_LEVELS.lastIndex) },
                modifier = Modifier.padding(top = 10.dp)
            )

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditButton(stringResource(R.string.gif_set_start), modifier = Modifier.weight(1.4f), onClick = {
                    changeRange(range.startAt(position.toFloat(), total, maxLength), Grab.START)
                })
                EditButton("-0.1", modifier = Modifier.weight(0.8f), onClick = { nudge(range, selected, -NUDGE_MS, total, maxLength, ::changeRange) })
                EditButton("+0.1", modifier = Modifier.weight(0.8f), onClick = { nudge(range, selected, NUDGE_MS, total, maxLength, ::changeRange) })
                EditButton(stringResource(R.string.gif_set_end), modifier = Modifier.weight(1.4f), onClick = {
                    changeRange(range.endAt(position.toFloat(), total, maxLength), Grab.END)
                })
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { zoom = (zoom - 1).coerceAtLeast(0) }, enabled = zoom > 0) {
                        Icon(painterResource(R.drawable.ic_remove), contentDescription = null, tint = Color.White)
                    }
                    IconButton(onClick = { zoom = (zoom + 1).coerceAtMost(ZOOM_LEVELS.lastIndex) }, enabled = zoom < ZOOM_LEVELS.lastIndex) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White)
                    }
                }
                IconButton(
                    onClick = { playing = !playing },
                    modifier = Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                ) {
                    Icon(
                        painter = if (playing) painterResource(R.drawable.ic_pause) else rememberVectorPainter(Icons.Filled.PlayArrow),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Box(Modifier.width(96.dp))
            }
        }
    }
}

private fun nudge(
    range: MsRange,
    handle: Grab,
    delta: Float,
    total: Float,
    maxLength: Float,
    apply: (MsRange, Grab) -> Unit
) {
    val next = if (handle == Grab.END) range.withEnd(range.endInclusive + delta, total, maxLength)
    else range.withStart(range.start + delta, maxLength)
    apply(next, handle)
}

@Composable
private fun ModeChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 13.sp,
        color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) MaterialTheme.colorScheme.primary else EditorColors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
private fun EditButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MaterialTheme(colorScheme = EditorColors, typography = MaterialTheme.typography) {
        StickyButton(text = label, onClick = onClick, secondary = true, compact = true, modifier = modifier)
    }
}

/** Reads one frame at a time off a single background thread and keeps the ones it has seen. */
private class FrameLoader(
    context: android.content.Context,
    source: String,
    private val headers: Map<String, String>,
    private val dispatcher: CoroutineDispatcher
) {
    private val appContext = context.applicationContext
    private val uri = source
    private var retriever: MediaMetadataRetriever? = null
    private var broken = false
    val cache = mutableStateMapOf<Long, ImageBitmap>()

    suspend fun load(timeMs: Long) {
        val key = timeMs / FRAME_STEP_MS
        if (cache.containsKey(key) || broken) return
        val frame = withContext(dispatcher) {
            runCatching {
                val reader = retriever ?: MediaMetadataRetriever().also {
                    if (uri.startsWith("http")) it.setDataSource(uri, headers) else it.setDataSource(appContext, Uri.parse(uri))
                    retriever = it
                }
                reader.getScaledFrameAtTime(key * FRAME_STEP_MS * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 160)
            }.onFailure { broken = true }.getOrNull()
        }
        if (frame != null) cache[key] = frame.asImageBitmap()
    }

    fun frame(timeMs: Long): ImageBitmap? = cache[timeMs / FRAME_STEP_MS]

    fun close() {
        runCatching { retriever?.release() }
        retriever = null
    }

    companion object {
        const val FRAME_STEP_MS = 500L
    }
}

@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
@Composable
private fun TrimTimeline(
    frames: FrameLoader,
    durationMs: Long,
    dpPerSec: Float,
    range: MsRange,
    positionMs: Long,
    playing: Boolean,
    selected: Grab,
    onSelect: (Grab) -> Unit,
    onRange: (MsRange, Grab) -> Unit,
    onSeek: (Long) -> Unit,
    onZoomStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val tilePx = with(density) { TILE_DP.dp.toPx() }
    val padPx = with(density) { EDGE_PAD_DP.dp.toPx() }
    val marginPx = with(density) { AUTO_MARGIN_DP.dp.toPx() }
    val autoPx = with(density) { AUTO_SPEED_DP.dp.toPx() }
    val tileMs = (TILE_DP / dpPerSec * 1000f).roundToInt().coerceAtLeast(1)
    val pxPerMs = tilePx / tileMs
    val tiles = ((durationMs + tileMs - 1) / tileMs).toInt().coerceAtLeast(1)
    val total = durationMs.toFloat()
    val maxLength = ANIMATED_MAX_MS.toFloat()
    val current by rememberUpdatedState(range)
    val position by rememberUpdatedState(positionMs)
    val rangeChanged by rememberUpdatedState(onRange)
    val seekTo by rememberUpdatedState(onSeek)
    val selectHandle by rememberUpdatedState(onSelect)
    val zoomStep by rememberUpdatedState(onZoomStep)
    var viewport by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf<Grab?>(null) }
    var edgeDir by remember { mutableIntStateOf(0) }

    fun scrollPx() = listState.firstVisibleItemIndex * tilePx + listState.firstVisibleItemScrollOffset
    fun screenX(ms: Float) = padPx + ms * pxPerMs - scrollPx()
    fun toDp(px: Float) = with(density) { px.toDp() }

    fun directionOf(mode: Grab, r: MsRange): Int {
        val left = if (mode == Grab.END) screenX(r.endInclusive) else screenX(r.start)
        val right = if (mode == Grab.START) screenX(r.start) else screenX(r.endInclusive)
        return when {
            left < marginPx -> -1
            right > viewport - marginPx -> 1
            else -> 0
        }
    }

    fun applyDelta(mode: Grab, deltaMs: Float): MsRange {
        val r = current
        val next = when (mode) {
            Grab.START -> r.withStart(r.start + deltaMs, maxLength)
            Grab.END -> r.withEnd(r.endInclusive + deltaMs, total, maxLength)
            Grab.MOVE -> r.moved(deltaMs, total)
        }
        rangeChanged(next, mode)
        return next
    }

    fun dragModifier(mode: Grab) = Modifier.pointerInput(pxPerMs, durationMs) {
        detectDragGestures(
            onDragStart = {
                dragging = mode
                if (mode != Grab.MOVE) selectHandle(mode)
            },
            onDragEnd = { dragging = null; edgeDir = 0 },
            onDragCancel = { dragging = null; edgeDir = 0 }
        ) { change, drag ->
            change.consume()
            val next = applyDelta(mode, drag.x / pxPerMs)
            edgeDir = directionOf(mode, next)
        }
    }

    // Zooming keeps the window where the user is looking at it.
    LaunchedEffect(dpPerSec) {
        val target = (current.start * pxPerMs - viewport / 4f).coerceAtLeast(0f)
        listState.scrollToItem((target / tilePx).toInt(), (target % tilePx).toInt())
    }

    // Near the edge of the strip a drag keeps scrolling it, and the dragged part follows.
    LaunchedEffect(dragging, edgeDir) {
        val mode = dragging ?: return@LaunchedEffect
        if (edgeDir == 0) return@LaunchedEffect
        while (isActive) {
            val moved = listState.scrollBy(edgeDir * autoPx)
            if (moved != 0f) applyDelta(mode, moved / pxPerMs)
            delay(AUTO_TICK_MS)
            val next = directionOf(mode, current)
            if (next != edgeDir) {
                edgeDir = next
                break
            }
        }
    }

    // While playing, the strip follows the white line when it leaves the screen.
    LaunchedEffect(positionMs / FOLLOW_STEP_MS, playing) {
        if (!playing || dragging != null) return@LaunchedEffect
        val x = screenX(positionMs.toFloat())
        if (x < 0f || x > viewport) listState.scrollBy(x - viewport * 0.25f)
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(TIMELINE_DP.dp)
            .onSizeChanged { viewport = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                // Two fingers zoom by one level per step; single-finger events are only watched, never consumed.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var base = 0f
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val distance = (pressed[0].position - pressed[1].position).getDistance()
                            if (base == 0f) base = distance
                            else if (distance > base * PINCH_STEP) {
                                zoomStep(1)
                                base = distance
                            } else if (distance < base / PINCH_STEP) {
                                zoomStep(-1)
                                base = distance
                            }
                        } else base = 0f
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = EDGE_PAD_DP.dp),
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).pointerInput(tileMs, durationMs) {
                detectTapGestures { at ->
                    seekTo(((at.x + scrollPx() - padPx) / pxPerMs).toLong())
                }
            }
        ) {
            items(tiles) { index ->
                val time = index.toLong() * tileMs + tileMs / 2
                LaunchedEffect(index, tileMs) { frames.load(time.coerceAtMost(durationMs)) }
                Box(Modifier.width(TILE_DP.dp).fillMaxHeight().background(EditorColors.surfaceContainerHigh)) {
                    frames.frame(time.coerceAtMost(durationMs))?.let {
                        Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }

        val startX = screenX(range.start)
        val endX = screenX(range.endInclusive)
        val primary = MaterialTheme.colorScheme.primary

        Box(
            Modifier
                .offset { IntOffset(startX.roundToInt(), 0) }
                .width(toDp(endX - startX))
                .fillMaxHeight()
                .background(primary.copy(alpha = 0.18f))
                .border(3.dp, primary)
                .then(dragModifier(Grab.MOVE))
                .pointerInput(pxPerMs) {
                    detectTapGestures { at -> seekTo((current.start + at.x / pxPerMs).toLong()) }
                }
        )

        val line = screenX(positionMs.toFloat())
        Box(Modifier.offset { IntOffset((line - 1f).roundToInt(), 0) }.width(2.dp).fillMaxHeight().background(Color.White))
        Box(
            Modifier
                .offset { IntOffset((line - with(density) { (SCRUB_ZONE_DP / 2).dp.toPx() }).roundToInt(), 0) }
                .width(SCRUB_ZONE_DP.dp)
                .fillMaxHeight()
                .pointerInput(pxPerMs, durationMs) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        seekTo((position + drag.x / pxPerMs).toLong())
                    }
                }
        )

        HandleBar(
            startSide = true,
            active = selected == Grab.START,
            barOffset = startX - with(density) { HANDLE_DP.dp.toPx() }
        )
        HandleBar(startSide = false, active = selected == Grab.END, barOffset = endX)
        Box(
            Modifier
                .offset { IntOffset((startX - with(density) { ZONE_OUT_DP.dp.toPx() }).roundToInt(), 0) }
                .width(ZONE_WIDTH_DP.dp)
                .fillMaxHeight()
                .then(dragModifier(Grab.START))
        )
        Box(
            Modifier
                .offset { IntOffset((endX - with(density) { ZONE_IN_DP.dp.toPx() }).roundToInt(), 0) }
                .width(ZONE_WIDTH_DP.dp)
                .fillMaxHeight()
                .then(dragModifier(Grab.END))
        )
    }
}

@Composable
private fun HandleBar(startSide: Boolean, active: Boolean, barOffset: Float) {
    val shape = if (startSide) RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
    else RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset(barOffset.roundToInt(), 0) }
            .width(HANDLE_DP.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary)
            .border(if (active) 2.dp else 0.dp, if (active) Color.White else Color.Transparent, shape)
    ) {
        Box(Modifier.width(3.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(Color.Black.copy(alpha = 0.55f)))
    }
}

private const val AUTO_TICK_MS = 16L
private const val FOLLOW_STEP_MS = 200L
