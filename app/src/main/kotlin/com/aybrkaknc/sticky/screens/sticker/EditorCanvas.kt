package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.kit.StickyType
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val CROP_COMMIT_DELAY_MS = 400L
private const val POPUP_MS = 1300L
private const val LOW_QUALITY = 95
private val GESTURE_TOOLS = setOf(Tool.TEXT, Tool.OUTLINE, Tool.SHADOW, Tool.FILTER)

@Suppress("ViewModelForwarding")
@Composable
fun EditorCanvas(
    vm: StickerEditorViewModel,
    onPickImage: () -> Unit,
    onOpenSave: () -> Unit,
    onReapplyBackground: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cutout = vm.validCutout
    val tool = vm.tool

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(cutout, tool) {
                if (cutout == null || tool != null) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (awaitLongPressOrCancellation(down.id) != null) {
                        vm.comparing = true
                        waitForUpOrCancellation()
                        vm.comparing = false
                    }
                }
            }
    ) {
        CheckerSquare {
            val original = vm.original
            when {
                vm.source == null -> EmptyCanvas(onPickImage = onPickImage, onText = vm::startText)
                vm.comparing && original != null -> BitmapView(original)
                tool == Tool.CROP && vm.source == Source.IMAGE -> CropSurface(vm)
                tool == Tool.BACKGROUND && vm.source == Source.IMAGE -> BackgroundSurface(vm)
                else -> vm.previewInfo?.let { BitmapView(it.bitmap) }
            }
        }

        if (vm.removing) ScanOverlay()
        if (tool in GESTURE_TOOLS) ParamGestureLayer(vm)
        if (vm.source != null) Overlays(vm, onOpenSave, onReapplyBackground)
    }
}

@Composable
private fun Overlays(
    vm: StickerEditorViewModel,
    onOpenSave: () -> Unit,
    onReapplyBackground: () -> Unit
) = Box(modifier = Modifier.fillMaxSize()) {
    val popup = vm.popup
    LaunchedEffect(popup?.id) {
        val id = popup?.id ?: return@LaunchedEffect
        delay(POPUP_MS)
        if (vm.popup?.id == id) vm.popup = null
    }

    if (vm.tool == null) {
        val info = vm.previewInfo
        val kb = info?.let { (it.webp.bytes.size + 999) / 1000 }
        val quality = info?.webp?.quality ?: LOW_QUALITY
        CanvasChip(
            text = if (kb == null) "$STICKER_SIZE × $STICKER_SIZE" else stringResource(R.string.chip_size, kb) +
                if (quality < LOW_QUALITY) stringResource(R.string.chip_quality, quality) else "",
            warn = info != null && info.webp.bytes.size > STICKER_MAX_BYTES,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
        )
        CanvasChip(
            text = if (vm.hasEmoji) vm.settings.emojis.joinToString(" ") else stringResource(R.string.chip_emoji_pick),
            warn = !vm.hasEmoji,
            onClick = onOpenSave,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        )
        if (vm.backgroundStale) StaleBackgroundChip(
            onReapply = onReapplyBackground,
            modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
        )
    }

    if (popup != null) Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.6f),
        contentColor = Color.White,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(text = stringResource(popup.label), style = MaterialTheme.typography.titleSmall)
            Text(text = popup.value, style = MaterialTheme.typography.titleSmall)
        }
    }

    if (vm.tool in GESTURE_TOOLS && !vm.gestureHintSeen) CanvasChip(
        text = stringResource(R.string.gesture_hint),
        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
    )
}

@Composable
private fun CanvasChip(
    text: String,
    modifier: Modifier = Modifier,
    warn: Boolean = false,
    onClick: (() -> Unit)? = null
) = Surface(
    shape = RoundedCornerShape(50),
    color = if (warn) MaterialTheme.colorScheme.tertiary else Color.Black.copy(alpha = 0.7f),
    contentColor = if (warn) MaterialTheme.colorScheme.onTertiary else Color.White,
    modifier = modifier.let { if (onClick != null) it.clickable(onClick = onClick) else it }
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun StaleBackgroundChip(onReapply: () -> Unit, modifier: Modifier = Modifier) = Surface(
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.tertiary,
    contentColor = MaterialTheme.colorScheme.onTertiary,
    modifier = modifier
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
        Text(text = stringResource(R.string.bg_stale), style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = onReapply) {
            Text(text = stringResource(R.string.bg_reapply), color = MaterialTheme.colorScheme.onTertiary)
        }
    }
}

@Composable
private fun EmptyCanvas(onPickImage: () -> Unit, onText: () -> Unit) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
        .fillMaxSize()
        .padding(24.dp)
) {
    Box(modifier = Modifier.weight(1f))
    Text(text = stringResource(R.string.empty_title), style = StickyType.B2)
    Text(
        text = stringResource(R.string.empty_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    StickyButton(text = stringResource(R.string.choose_from_gallery), onClick = onPickImage)
    StickyButton(text = stringResource(R.string.use_text), onClick = onText, secondary = true)
    Box(modifier = Modifier.weight(1f))
}

/** Horizontal drag changes the value, vertical drag moves to the next parameter. */
@Composable
private fun ParamGestureLayer(vm: StickerEditorViewModel) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val slop = with(density) { 8.dp.toPx() }
    val stepPx = with(density) { 38.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(vm.tool) {
                var axis = 0
                var accX = 0f
                var accY = 0f
                var lastStepY = 0f
                var startValue = 0f
                detectDragGestures(
                    onDragStart = {
                        axis = 0
                        accX = 0f
                        accY = 0f
                        lastStepY = 0f
                        vm.gestureHintSeen = true
                        startValue = vm.params.getOrNull(vm.paramIndex)?.read(vm) ?: 0f
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        accX += drag.x
                        accY += drag.y
                        if (axis == 0 && max(abs(accX), abs(accY)) > slop) {
                            axis = if (abs(accY) > abs(accX)) 2 else 1
                        }
                        val param = vm.params.getOrNull(vm.paramIndex) ?: return@detectDragGestures
                        if (axis == 1) {
                            val span = param.range.endInclusive - param.range.start
                            val snapped = ((startValue + accX / size.width * span) / param.step).roundToInt() * param.step
                            param.write(vm, snapped.coerceIn(param.range))
                            vm.showPopup(param, context)
                        } else if (axis == 2 && abs(accY - lastStepY) > stepPx) {
                            vm.selectParam(vm.paramIndex + if (accY > lastStepY) 1 else -1)
                            lastStepY = accY
                            accX = 0f
                            vm.params.getOrNull(vm.paramIndex)?.let {
                                startValue = it.read(vm)
                                vm.showPopup(it, context)
                            }
                        }
                    }
                )
            }
    )
}

@OptIn(FlowPreview::class)
@Composable
private fun CropSurface(vm: StickerEditorViewModel) {
    val bitmap = vm.original ?: return
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }

    LaunchedEffect(vm) {
        snapshotFlow { vm.settings.crop }.debounce(CROP_COMMIT_DELAY_MS).collect { vm.commit() }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(bitmap) {
                detectTransformGestures { _, pan, zoom, _ ->
                    vm.change(live = true) { settings ->
                        val crop = settings.crop
                        settings.copy(
                            crop = crop.copy(
                                multiplier = (crop.multiplier * zoom).coerceIn(0.3f, 8f),
                                offsetX = crop.offsetX + pan.x / size.width,
                                offsetY = crop.offsetY + pan.y / size.height
                            )
                        )
                    }
                }
            }
    ) {
        drawContext.canvas.nativeCanvas.drawCropped(bitmap, vm.settings.crop, size.width, paint)

        val grid = Color.White.copy(alpha = 0.5f)
        for (i in 1..2) {
            val offset = size.width * i / 3f
            drawLine(grid, Offset(offset, 0f), Offset(offset, size.height), 1.dp.toPx())
            drawLine(grid, Offset(0f, offset), Offset(size.width, offset), 1.dp.toPx())
        }
        drawRect(Color.White, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
private fun BackgroundSurface(vm: StickerEditorViewModel) {
    val cutout = vm.validCutout
    val crop = vm.settings.crop
    val cropped = remember(vm.original, crop) { vm.original?.cropped(crop) }
    val shown = cutout?.bitmap ?: cropped ?: return

    Box(modifier = Modifier.fillMaxSize()) {
        BitmapView(bitmap = shown, version = vm.cutoutVersion)
        if (cutout != null) Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(cutout.source) {
                    var last = Offset.Zero
                    fun toBitmap(position: Offset) = Offset(
                        position.x / size.width * cutout.source.width,
                        position.y / size.height * cutout.source.height
                    )
                    detectDragGestures(
                        onDragStart = { start ->
                            vm.beginStroke()
                            last = toBitmap(start)
                            vm.brush(last.x, last.y, last.x, last.y, vm.brushRadius, vm.brushErase)
                        },
                        onDrag = { change, _ ->
                            val point = toBitmap(change.position)
                            vm.brush(last.x, last.y, point.x, point.y, vm.brushRadius, vm.brushErase)
                            last = point
                        }
                    )
                }
        )
    }
}
