package com.aybrkaknc.sticky.screens.gif

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MAX_MS
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TICK_MS = 50L
private const val SEEK_BACK_MS = 100L
private const val MIN_RANGE_MS = 500f
private const val TILE_DP = 64
private const val TIMELINE_DP = 76
private const val EDGE_DP = 26
private val ZOOM_LEVELS = listOf(4f, 8f, 16f, 32f, 64f, 128f)
private const val DEFAULT_ZOOM = 2

/**
 * Full-screen trimmer: the video on top, a scrolling frame timeline below. The window on the timeline is the
 * part that is kept (up to 10 s): drag its edges to resize it, drag inside to slide it, tap the timeline to jump.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun VideoRangePicker(
    source: String,
    durationMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (startMs: Long, endMs: Long) -> Unit
) {
    val context = LocalContext.current
    var range by remember(source) { mutableStateOf(0f..minOf(durationMs, ANIMATED_MAX_MS.toLong()).toFloat()) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var zoom by remember { mutableIntStateOf(DEFAULT_ZOOM) }
    var aspect by remember(source) { mutableFloatStateOf(16f / 9f) }

    val player = remember(source) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(source))
            volume = 0f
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

    LaunchedEffect(playing, range) {
        player.playWhenReady = playing
        if (!playing) return@LaunchedEffect
        val start = range.start.toLong()
        val end = range.endInclusive.toLong()
        if (player.currentPosition !in start until end) player.seekTo(start)
        while (isActive) {
            if (player.currentPosition >= end) player.seekTo(start)
            position = player.currentPosition
            delay(TICK_MS)
        }
    }

    val frames = remember(source) { FrameLoader(context, source, Dispatchers.IO.limitedParallelism(1)) }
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
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onConfirm(range.start.toLong(), range.endInclusive.toLong()) }) {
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
            }

            Text(
                text = stringResource(R.string.gif_range_value, range.start / 1000f, range.endInclusive / 1000f) +
                    "  ·  %.1f s".format((range.endInclusive - range.start) / 1000f),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)
            )

            TrimTimeline(
                frames = frames,
                durationMs = durationMs,
                dpPerSec = ZOOM_LEVELS[zoom],
                range = range,
                positionMs = position,
                onRange = { new, seekMs ->
                    playing = false
                    range = new
                    position = seekMs
                    player.seekTo(seekMs)
                },
                modifier = Modifier.padding(vertical = 12.dp)
            )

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

private enum class Grab { START, END, MOVE }

/** Reads one frame at a time off a single background thread and keeps the ones it has seen. */
private class FrameLoader(context: android.content.Context, source: String, private val dispatcher: CoroutineDispatcher) {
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
                    if (uri.startsWith("http")) it.setDataSource(uri, emptyMap()) else it.setDataSource(appContext, Uri.parse(uri))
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

@Composable
private fun TrimTimeline(
    frames: FrameLoader,
    durationMs: Long,
    dpPerSec: Float,
    range: ClosedFloatingPointRange<Float>,
    positionMs: Long,
    onRange: (ClosedFloatingPointRange<Float>, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val tilePx = with(density) { TILE_DP.dp.toPx() }
    val tileMs = (TILE_DP / dpPerSec * 1000f).roundToInt().coerceAtLeast(1)
    val pxPerMs = tilePx / tileMs
    val tiles = ((durationMs + tileMs - 1) / tileMs).toInt().coerceAtLeast(1)
    val total = durationMs.toFloat()
    val current by rememberUpdatedState(range)
    val reach = with(density) { EDGE_DP.dp.toPx() }
    val maxLength = ANIMATED_MAX_MS.toFloat()
    var viewport by remember { mutableIntStateOf(1) }

    fun scrollPx() = listState.firstVisibleItemIndex * tilePx + listState.firstVisibleItemScrollOffset
    fun screenX(ms: Float) = ms * pxPerMs - scrollPx()
    fun toDp(px: Float) = with(density) { px.toDp() }

    // Zooming keeps the window where the user is looking at it.
    LaunchedEffect(dpPerSec) {
        val target = (current.start * pxPerMs - viewport / 4f).coerceAtLeast(0f)
        listState.scrollToItem((target / tilePx).toInt(), (target % tilePx).toInt())
    }

    Box(modifier.fillMaxWidth().height(TIMELINE_DP.dp).onSizeChanged { viewport = it.width.coerceAtLeast(1) }.clip(RoundedCornerShape(6.dp))) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxSize().pointerInput(tileMs, durationMs) {
                detectTapGestures { at ->
                    val length = current.endInclusive - current.start
                    val centre = (at.x + listState.firstVisibleItemIndex * tilePx + listState.firstVisibleItemScrollOffset) / pxPerMs
                    val start = (centre - length / 2).coerceIn(0f, total - length)
                    onRange(start..(start + length), start.toLong())
                }
            }
        ) {
            items(tiles) { index ->
                val time = index.toLong() * tileMs + tileMs / 2
                LaunchedEffect(index, tileMs) { frames.load(time.coerceAtMost(durationMs)) }
                Box(Modifier.width(TILE_DP.dp).fillMaxHeight().background(Color(0xFF1C1C20))) {
                    frames.frame(time.coerceAtMost(durationMs))?.let {
                        Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }

        val startX = screenX(range.start)
        val widthPx = (range.endInclusive - range.start) * pxPerMs

        Box(
            Modifier
                .offset { IntOffset(startX.roundToInt(), 0) }
                .width(toDp(widthPx))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                .pointerInput(pxPerMs, durationMs) {
                    var grab: Grab? = null
                    detectDragGestures(
                        onDragStart = { at ->
                            val width = (current.endInclusive - current.start) * pxPerMs
                            grab = when {
                                width < reach * 2.5f -> Grab.MOVE
                                abs(at.x) <= reach -> Grab.START
                                abs(at.x - width) <= reach -> Grab.END
                                else -> Grab.MOVE
                            }
                        },
                        onDragEnd = { grab = null },
                        onDragCancel = { grab = null }
                    ) { change, drag ->
                        val mode = grab ?: return@detectDragGestures
                        change.consume()
                        val delta = drag.x / pxPerMs
                        var start = current.start
                        var end = current.endInclusive
                        when (mode) {
                            Grab.START -> start = (start + delta).coerceIn(maxOf(0f, end - maxLength), end - MIN_RANGE_MS)
                            Grab.END -> end = (end + delta).coerceIn(start + MIN_RANGE_MS, minOf(total, start + maxLength))
                            Grab.MOVE -> {
                                val length = end - start
                                start = (start + delta).coerceIn(0f, total - length)
                                end = start + length
                            }
                        }
                        val seek = if (mode == Grab.END) (end - SEEK_BACK_MS).coerceAtLeast(0f) else start
                        onRange(start..end, seek.toLong())
                    }
                }
        )

        val line = screenX(positionMs.toFloat().coerceIn(range.start, range.endInclusive))
        Box(Modifier.offset { IntOffset((line - 1f).roundToInt(), 0) }.width(2.dp).fillMaxHeight().background(Color.White))
    }
}
