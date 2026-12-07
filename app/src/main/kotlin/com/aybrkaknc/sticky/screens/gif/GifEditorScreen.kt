@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aybrkaknc.sticky.screens.gif

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.filled.Warning
import com.aybrkaknc.sticky.ui.components.AppBarAction
import com.aybrkaknc.sticky.ui.components.StickySheet
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.aybrkaknc.sticky.ui.components.StickySnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.screens.EditorColors
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MAX_BYTES
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.videoDurationMs
import com.aybrkaknc.sticky.stickers.shareStickerBytes
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.StickerEmojiPicker
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.util.findActivity
import com.aybrkaknc.sticky.util.safeBack
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val GifTools = listOf(
    Triple(GifTool.CROP, R.string.step_crop, R.drawable.ic_crop),
    Triple(GifTool.FRAMES, R.string.gif_tool_frames, R.drawable.ic_frames),
    Triple(GifTool.SPEED, R.string.gif_tool_speed, R.drawable.ic_speed),
    Triple(GifTool.TEXT, R.string.text, R.drawable.text),
    Triple(GifTool.FILTER, R.string.tool_filter, R.drawable.ic_vintage),
    Triple(GifTool.ADJUST, R.string.tool_adjust, R.drawable.ic_tune),
    Triple(GifTool.QUALITY, R.string.gif_tool_quality, R.drawable.ic_quality),
    Triple(GifTool.RANGE, R.string.gif_tool_range, R.drawable.ic_range)
)

private const val STRIP_THUMB = 48
private const val MIN_FRAME_PAUSE_MS = 1L

@Suppress("ViewModelInjection", "LongMethod", "LongParameterList", "ModifierMissing")
@Destination<RootGraph>
@Composable
fun GifEditorScreen(
    kind: String,
    uris: String,
    packId: Long = 0L,
    startMs: Long = 0L,
    endMs: Long = 0L,
    photoMs: Int = 500,
    link: String = "",
    mediaId: Long = 0L
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val vm = viewModel<GifEditorViewModel>()
    val pack by Database.pack(packId).collectAsState(initial = null)
    val snackbar = remember { SnackbarHostState() }
    var confirmDiscard by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }
    var showRange by remember { mutableStateOf(false) }
    val canRange = kind == GifSourceKind.VIDEO.name

    LaunchedEffect(mediaId) {
        if (mediaId > 0 && vm.emojis.isEmpty()) {
            withContext(Dispatchers.IO) { Database.mediaBlocking(mediaId) }?.let { vm.emojis = it.emojis }
        }
    }

    LaunchedEffect(Unit) {
        vm.load(
            GifSourceKind.valueOf(kind),
            uris.split('\n').filter { it.isNotBlank() }.map(Uri::parse),
            startMs,
            endMs,
            photoMs
        )
    }

    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }

    val leave: () -> Unit = { if (vm.dirty) confirmDiscard = true else navigator.safeBack() }
    BackHandler { if (vm.tool != null) vm.tool = null else leave() }

    if (confirmDiscard) ConfirmationDialog(
        icon = Icons.Filled.Warning,
        danger = true,
        title = stringResource(R.string.discard_title),
        question = stringResource(R.string.discard_question),
        onDismiss = { confirmed ->
            confirmDiscard = false
            if (confirmed) navigator.safeBack()
        }
    )

    MaterialTheme(colorScheme = EditorColors, typography = MaterialTheme.typography) {
        Scaffold(
            modifier = Modifier.systemGestureExclusion(),
            containerColor = Color.Black,
            snackbarHost = { StickySnackbarHost(snackbar) },
            topBar = { GifTopBar(vm, onBack = leave) },
            bottomBar = {
                val edit = vm.edit
                if (edit != null) Column(Modifier.navigationBarsPadding()) {
                    if (vm.tool != null) GifToolPanel(vm, edit)
                    GifToolBar(vm, canRange, onRange = { showRange = true })
                    StickyButton(
                        text = stringResource(R.string.tab_save_title),
                        onClick = { showSave = true },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        ) { padding ->
            val edit = vm.edit
            when {
                vm.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(progress = { vm.progress.coerceIn(0.02f, 1f) })
                        Text(stringResource(R.string.gif_loading), color = Color.White)
                    }
                }
                vm.failed -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.gif_load_failed), color = Color.White, textAlign = TextAlign.Center)
                }
                edit != null -> Column(Modifier.fillMaxSize().padding(padding)) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        GifPreview(vm, edit, minOf(maxWidth, maxHeight))
                    }
                    GifStrip(vm, edit)
                }
            }
        }

        if (showRange && link.isNotBlank()) VideoLinkFlow(
            packId = packId,
            link = link,
            knownMs = 0,
            onDismiss = { showRange = false },
            onFinish = {},
            onClip = { uri, length ->
                showRange = false
                vm.reload(uri, 0, length)
            }
        ) else if (showRange) {
            val source = uris.lines().firstOrNull { it.isNotBlank() }?.let(Uri::parse)
            val length by produceState(0L, source) { value = source?.let { withContext(Dispatchers.IO) { videoDurationMs(context, it) } } ?: 0L }
            if (source != null && length > 0) VideoRangePicker(
                source = source.toString(),
                durationMs = length,
                onDismiss = { showRange = false },
                onConfirm = { from, to ->
                    showRange = false
                    vm.reload(source, from, to)
                }
            )
        }

        if (showSave) GifSaveSheet(
            vm = vm,
            packId = packId,
            mediaId = mediaId,
            packName = pack?.pack?.name.takeIf { mediaId == 0L },
            packStickerCount = pack?.stickers?.size ?: 0,
            onDismiss = { showSave = false },
            snackbar = snackbar,
            onSaveFinish = { navigator.safeBack() }
        )
    }
}

@Composable
private fun GifTopBar(vm: GifEditorViewModel, onBack: () -> Unit) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)
) {
    AppBarAction(icon = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), onClick = onBack)
    Text(
        text = stringResource(R.string.gif_editor_title),
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.weight(1f)
    )
    AppBarAction(painter = painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.undo), onClick = { if (vm.undoCount > 0) vm.undo() })
    AppBarAction(painter = painterResource(R.drawable.ic_redo), contentDescription = stringResource(R.string.redo), onClick = { if (vm.redoCount > 0) vm.redo() })
}

@Composable
private fun GifPreview(vm: GifEditorViewModel, edit: GifEdit, side: androidx.compose.ui.unit.Dp) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var fade by remember { mutableFloatStateOf(1f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sidePx = with(density) { side.toPx() }

    LaunchedEffect(edit, vm.playing, vm.selected) {
        if (vm.playing) {
            while (isActive) {
                for (index in edit.trimStart..edit.trimEnd) {
                    val frame = edit.frames.getOrNull(index) ?: continue
                    val started = System.currentTimeMillis()
                    vm.shown = index
                    fade = edit.fadeAlpha(index - edit.trimStart)
                    vm.proxy(frame)?.let { image = it }
                    val spent = System.currentTimeMillis() - started
                    delay((edit.durationMs(frame) - spent).coerceAtLeast(MIN_FRAME_PAUSE_MS))
                }
            }
        } else {
            val index = vm.selected.coerceIn(0, edit.frames.lastIndex)
            vm.shown = index
            fade = edit.fadeAlpha(index - edit.trimStart)
            vm.full(edit.frames[index])?.let { image = it }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(side)
            .background(EditorColors.surface)
            .pointerInput(Unit) { detectTapGestures { vm.playing = !vm.playing } }
            .pointerInput(vm.tool) {
                when (vm.tool) {
                    GifTool.CROP -> detectTransformGestures { _, pan, zoom, _ ->
                        vm.change(live = true) {
                            it.copy(
                                crop = it.crop.copy(
                                    multiplier = (it.crop.multiplier * zoom).coerceIn(0.3f, 4f),
                                    offsetX = it.crop.offsetX + pan.x / sidePx,
                                    offsetY = it.crop.offsetY + pan.y / sidePx
                                )
                            )
                        }
                    }
                    GifTool.TEXT -> detectDragGestures(onDragEnd = vm::endLive) { change, drag ->
                        change.consume()
                        val at = vm.layer
                        vm.change(live = true) { edit ->
                            if (at !in edit.overlays.indices) edit
                            else edit.copy(
                                overlays = edit.overlays.mapIndexed { i, layer ->
                                    if (i == at) layer.copy(x = layer.x + drag.x / sidePx * 100f, y = layer.y + drag.y / sidePx * 100f) else layer
                                }
                            )
                        }
                    }
                    else -> Unit
                }
            }
    ) {
        image?.let { Image(bitmap = it, contentDescription = null, alpha = fade, modifier = Modifier.fillMaxSize()) }
        if (!vm.playing) Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
        ) {
            Text("▶", color = Color.White, fontSize = 22.sp)
        }
        GifBadges(vm, edit)
    }
}

@Composable
private fun GifBadges(vm: GifEditorViewModel, edit: GifEdit) = Box(Modifier.fillMaxSize().padding(8.dp)) {
    Text(
        text = stringResource(R.string.gif_info, edit.totalMs / 1000f, edit.active.size),
        color = Color.White,
        fontSize = 11.sp,
        modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
    val size = vm.size
    val label = when {
        size !is GifSize.Done -> stringResource(R.string.gif_size_working)
        size.result == null -> stringResource(R.string.gif_size_too_big)
        else -> stringResource(R.string.gif_size_value, (size.result.bytes.size + 999) / 1000, ANIMATED_MAX_BYTES / 1000)
    }
    Text(
        text = label,
        color = Color.White,
        fontSize = 11.sp,
        modifier = Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun GifStrip(vm: GifEditorViewModel, edit: GifEdit) = Column(Modifier.padding(vertical = 6.dp)) {
    val listState = rememberLazyListState()
    LaunchedEffect(vm.selected, vm.playing) {
        if (!vm.playing) listState.animateScrollToItem((vm.selected - 2).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth().height(STRIP_THUMB.dp)
    ) {
        itemsIndexed(edit.frames) { index, frame ->
            val thumb by produceState<ImageBitmap?>(null, frame.id) {
                value = withContext(Dispatchers.Default) { vm.thumbnail(frame, STRIP_THUMB * 2) }
            }
            val inRange = index in edit.trimStart..edit.trimEnd
            val current = index == (if (vm.playing) vm.shown else vm.selected)
            Box(
                modifier = Modifier
                    .size(STRIP_THUMB.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(EditorColors.surfaceVariant)
                    .alpha(if (inRange) 1f else 0.35f)
                    .border(
                        if (current) 2.dp else if (index == edit.trimStart || index == edit.trimEnd) 3.dp else 0.dp,
                        if (current) Color.White else MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable {
                        vm.playing = false
                        vm.selected = index
                    }
            ) {
                thumb?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
        }
    }
    if (edit.frames.size > 1) Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        val at = vm.selected.coerceIn(0, edit.frames.lastIndex)
        StickyButton(
            text = "-1",
            onClick = { vm.playing = false; vm.selected = (at - 1).coerceAtLeast(0) },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(0.6f)
        )
        StickyButton(
            text = stringResource(R.string.gif_set_start),
            onClick = { vm.change { it.withFrames(it.frames, start = at, end = maxOf(at, it.trimEnd)) } },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(1.4f)
        )
        StickyButton(
            text = stringResource(R.string.gif_set_end),
            onClick = { vm.change { it.withFrames(it.frames, start = minOf(at, it.trimStart), end = at) } },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(1.4f)
        )
        StickyButton(
            text = "+1",
            onClick = { vm.playing = false; vm.selected = (at + 1).coerceAtMost(edit.frames.lastIndex) },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun GifToolBar(vm: GifEditorViewModel, canRange: Boolean, onRange: () -> Unit) = Row(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)
) {
    GifTools.filter { it.first != GifTool.RANGE || canRange }.forEach { (tool, label, icon) ->
        val active = vm.tool == tool
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { if (tool == GifTool.RANGE) onRange() else vm.tool = if (active) null else tool }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else EditorColors.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(label),
                fontSize = 11.sp,
                maxLines = 1,
                color = if (active) MaterialTheme.colorScheme.primary else EditorColors.onSurfaceVariant
            )
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun GifSaveSheet(
    vm: GifEditorViewModel,
    packId: Long,
    mediaId: Long,
    packName: String?,
    packStickerCount: Int,
    snackbar: SnackbarHostState,
    onDismiss: () -> Unit,
    onSaveFinish: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val saveWebp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/webp")) { uri ->
        writeCopy(context, uri, pending)
    }
    val saveGif = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/gif")) { uri ->
        writeCopy(context, uri, pending)
    }
    val size = vm.size
    val fits = size is GifSize.Done && size.result != null

    StickySheet(onDismissRequest = onDismiss, fullHeight = true) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)
        ) {
            Text(text = stringResource(R.string.tab_save_title), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for (index in 0 until GIF_MAX_EMOJIS) {
                    val emoji = vm.emojis.getOrNull(index)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .background(if (emoji != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .border(StickyKit.TileBorder, StickyKit.ink)
                            .clickable(enabled = emoji != null) { vm.emojis = vm.emojis.filterIndexed { i, _ -> i != index } }
                    ) { Text(text = emoji ?: "+", fontSize = 26.sp) }
                }
            }
            StickerEmojiPicker(onPicked = { picked ->
                if (vm.emojis.size < GIF_MAX_EMOJIS && picked !in vm.emojis) vm.emojis = vm.emojis + picked
            })
            Text(
                text = when {
                    size !is GifSize.Done -> stringResource(R.string.gif_size_working)
                    size.result == null -> stringResource(R.string.gif_size_too_big)
                    else -> stringResource(R.string.gif_size_value, (size.result.bytes.size + 999) / 1000, ANIMATED_MAX_BYTES / 1000)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StickyButton(
                text = stringResource(
                    when {
                        mediaId > 0 -> R.string.save_changes
                        packName != null -> R.string.add_to_pack
                        else -> R.string.save_to_library
                    }
                ),
                enabled = vm.emojis.isNotEmpty() && !busy && fits,
                onClick = {
                    scope.launch {
                        busy = true
                        val media = vm.save(mediaId)
                        if (media != null && packId > 0 && mediaId == 0L) {
                            with(context) { StickerRepository.addToPack(packId, listOf(media.id)) }
                        }
                        busy = false
                        if (media != null) {
                            onDismiss()
                            onSaveFinish()
                        } else snackbar.showSnackbar(context.getString(R.string.error_save_failed))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            StickyButton(
                text = stringResource(R.string.gif_copy_webp),
                secondary = true,
                enabled = !busy && fits,
                onClick = {
                    scope.launch {
                        busy = true
                        pending = vm.encoded()?.bytes
                        busy = false
                        if (pending != null) saveWebp.launch("sticker.webp")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            StickyButton(
                text = stringResource(R.string.gif_copy_gif),
                secondary = true,
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        pending = vm.gifBytes()
                        busy = false
                        if (pending != null) saveGif.launch("sticker.gif")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            StickyButton(
                text = stringResource(R.string.share),
                secondary = true,
                enabled = !busy && fits,
                onClick = {
                    scope.launch {
                        busy = true
                        val bytes = vm.encoded()?.bytes
                        busy = false
                        if (bytes != null) context.shareStickerBytes(bytes)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (packName != null) Text(
                text = stringResource(R.string.check_pack, packName) + " · " + stringResource(R.string.pack_count, packStickerCount + 1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun writeCopy(context: android.content.Context, uri: Uri?, bytes: ByteArray?) {
    if (uri == null || bytes == null) return
    val ok = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
    }.getOrDefault(false)
    Toast.makeText(context, if (ok) R.string.copy_saved else R.string.error_save_failed, Toast.LENGTH_SHORT).show()
}
