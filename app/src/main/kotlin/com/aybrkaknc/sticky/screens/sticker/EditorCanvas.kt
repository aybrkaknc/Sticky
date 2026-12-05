package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.debounce
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val CROP_COMMIT_DELAY_MS = 400L
private const val POPUP_MS = 1300L
private const val HINT_MS = 3500L
private const val MAX_BRUSH_ZOOM = 6f
private val TEXT_GRAB = 20.dp
private val HANDLE_GRAB = 28.dp
private val CROP_INSET = 32.dp
private val GESTURE_TOOLS = setOf(Tool.TEXT, Tool.OUTLINE, Tool.SHADOW, Tool.FILTER, Tool.ADJUST)

@Suppress("ViewModelForwarding")
@Composable
fun EditorCanvas(
    vm: StickerEditorViewModel,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit,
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
                vm.source == null -> EmptyCanvas(onPickImage = onPickImage, onTakePhoto = onTakePhoto, onText = vm::startText)
                vm.comparing && original != null -> BitmapView(original)
                tool == Tool.CROP && vm.source == Source.IMAGE ->
                    // Inset so the frame never sits under the system back gesture zone at the screen edge.
                    Box(modifier = Modifier.fillMaxSize().padding(CROP_INSET)) { CropSurface(vm) }
                tool == Tool.BACKGROUND && vm.source == Source.IMAGE -> BackgroundSurface(vm)
                else -> vm.previewInfo?.let { BitmapView(it.bitmap) }
            }
        }

        val deco = vm.settings.decoration
        LaunchedEffect(vm.source, deco.text, deco.textSize, deco.textStroke, deco.textX, deco.textY) { vm.refreshTextRect() }

        if (vm.removing) ScanOverlay()
        if (vm.smart.status == SmartStatus.PREPARING) ScanOverlay(label = stringResource(R.string.smart_preparing))
        if (tool == Tool.TEXT) TextFrame(vm)
        if (tool in GESTURE_TOOLS) ParamGestureLayer(vm)
        if (tool == null && !vm.comparing) TextTouchLayer(vm)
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
        // Size and emoji live in the save sheet; the canvas only warns when the file is too big for WhatsApp.
        val info = vm.previewInfo
        if (info != null && info.webp.bytes.size > STICKER_MAX_BYTES) CanvasChip(
            text = stringResource(R.string.chip_size, (info.webp.bytes.size + 999) / 1000),
            warn = true,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
        )
        if (vm.backgroundStale) StaleBackgroundChip(
            onReapply = onReapplyBackground,
            modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
        )
    }

    ParamMenuOverlay(vm)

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

    LaunchedEffect(vm.tool) {
        if (vm.tool in GESTURE_TOOLS) {
            delay(HINT_MS)
            vm.gestureHintSeen = true
        }
    }
    if (vm.tool in GESTURE_TOOLS && vm.tool !in PanelTools && !vm.gestureHintSeen) CanvasChip(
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
        StickyTextButton(onClick = onReapply) {
            Text(text = stringResource(R.string.bg_reapply), color = MaterialTheme.colorScheme.onTertiary)
        }
    }
}

@Composable
private fun EmptyCanvas(onPickImage: () -> Unit, onTakePhoto: () -> Unit, onText: () -> Unit) = Column(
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
    StickyButton(text = stringResource(R.string.take_photo), onClick = onTakePhoto, secondary = true)
    StickyButton(text = stringResource(R.string.use_text), onClick = onText, secondary = true)
    Box(modifier = Modifier.weight(1f))
}

/** Whether [point], in canvas pixels, is on the text whose box is [rect] in the 512 px sticker, within [grab] pixels. */
private fun hitsText(rect: RectF, point: Offset, side: Int, grab: Float): Boolean {
    val scale = side / STICKER_SIZE.toFloat()
    return point.x in (rect.left * scale - grab)..(rect.right * scale + grab) &&
        point.y in (rect.top * scale - grab)..(rect.bottom * scale + grab)
}

/** A dashed frame around the text while it is being edited. */
@Composable
private fun TextFrame(vm: StickerEditorViewModel) {
    val rect = vm.textRect ?: return
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scale = size.width / STICKER_SIZE
        val pad = 6.dp.toPx()
        drawRect(
            color = accent,
            topLeft = Offset(rect.left * scale - pad, rect.top * scale - pad),
            size = Size(rect.width() * scale + 2 * pad, rect.height() * scale + 2 * pad),
            style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        )
    }
}

/**
 * Lets the text be picked up straight from the picture, like in a photo editor: dragging it moves it, tapping it
 * opens the text tool. A touch anywhere else is left alone for the other gestures.
 */
@Composable
private fun TextTouchLayer(vm: StickerEditorViewModel) {
    if (vm.textRect == null) return
    val density = LocalDensity.current
    val slop = with(density) { 8.dp.toPx() }
    val grab = with(density) { TEXT_GRAB.toPx() }

    Box(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val box = vm.textRect ?: return@awaitEachGesture
                if (!hitsText(box, down.position, size.width, grab)) return@awaitEachGesture
                var travelled = 0f
                var pending = Offset.Zero
                var dragging = false
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val move = change.position - change.previousPosition
                    travelled += move.getDistance()
                    pending += move
                    if (travelled > slop) {
                        dragging = true
                        vm.moveText(pending.x / size.width, pending.y / size.height)
                        pending = Offset.Zero
                    }
                    change.consume()
                } while (event.changes.any { it.pressed })
                if (dragging) vm.commit() else vm.openTool(Tool.TEXT)
            }
        }
    )
}

/** Horizontal drag changes the value, vertical drag moves to the next parameter. */
@Composable
private fun ParamGestureLayer(vm: StickerEditorViewModel) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val slop = with(density) { 8.dp.toPx() }
    val stepPx = with(density) { 38.dp.toPx() }
    val grab = with(density) { TEXT_GRAB.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(vm.tool) {
                var axis = 0
                var accX = 0f
                var accY = 0f
                var lastStepY = 0f
                var startValue = 0f
                var movingText = false
                detectDragGestures(
                    onDragStart = { start ->
                        // A drag that starts on the text moves the text; anywhere else it changes a value.
                        movingText = vm.tool == Tool.TEXT && vm.textRect?.let { hitsText(it, start, size.width, grab) } == true
                        axis = 0
                        accX = 0f
                        accY = 0f
                        lastStepY = 0f
                        vm.gestureHintSeen = true
                        startValue = vm.params.getOrNull(vm.paramIndex)?.read(vm) ?: 0f
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        if (movingText) {
                            vm.moveText(drag.x / size.width, drag.y / size.height)
                            return@detectDragGestures
                        }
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
                            vm.paramMenu = true
                            vm.selectParam(vm.paramIndex + if (accY > lastStepY) 1 else -1)
                            lastStepY = accY
                            accX = 0f
                            vm.params.getOrNull(vm.paramIndex)?.let {
                                startValue = it.read(vm)
                                vm.showPopup(it, context)
                            }
                        }
                    },
                    onDragEnd = { vm.paramMenu = false },
                    onDragCancel = { vm.paramMenu = false }
                )
            }
    )
}

@OptIn(FlowPreview::class)
@Composable
private fun CropSurface(vm: StickerEditorViewModel) {
    val bitmap = vm.original ?: return
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(vm) {
        snapshotFlow { vm.settings.crop }.debounce(CROP_COMMIT_DELAY_MS).collect { vm.commit() }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(bitmap) {
                val grab = HANDLE_GRAB.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val handle = hitHandle(down.position, vm.settings.crop, size.width.toFloat(), grab)
                    do {
                        val event = awaitPointerEvent()
                        if (handle != null) {
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val move = change.position - change.previousPosition
                            vm.change(live = true) {
                                it.copy(crop = it.crop.resized(handle, move.x / size.width, move.y / size.height))
                            }
                            change.consume()
                        } else {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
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
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val crop = vm.settings.crop
        drawContext.canvas.nativeCanvas.drawCropped(bitmap, crop, size.width, paint)

        val frame = Rect(crop.left * size.width, crop.top * size.height, crop.right * size.width, crop.bottom * size.height)
        val shade = Color.Black.copy(alpha = 0.6f)
        drawRect(shade, Offset.Zero, Size(size.width, frame.top))
        drawRect(shade, Offset(0f, frame.bottom), Size(size.width, size.height - frame.bottom))
        drawRect(shade, Offset(0f, frame.top), Size(frame.left, frame.height))
        drawRect(shade, Offset(frame.right, frame.top), Size(size.width - frame.right, frame.height))

        val grid = Color.White.copy(alpha = 0.45f)
        for (i in 1..2) {
            val x = frame.left + frame.width * i / 3f
            val y = frame.top + frame.height * i / 3f
            drawLine(grid, Offset(x, frame.top), Offset(x, frame.bottom), 1.dp.toPx())
            drawLine(grid, Offset(frame.left, y), Offset(frame.right, y), 1.dp.toPx())
        }
        drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(width = 1.5.dp.toPx()))

        // Corner brackets and edge bars show where the frame can be grabbed.
        val arm = 22.dp.toPx().coerceAtMost(minOf(frame.width, frame.height) / 3f)
        val thick = 4.dp.toPx()
        val corners = listOf(
            Triple(frame.topLeft, 1f, 1f), Triple(Offset(frame.right, frame.top), -1f, 1f),
            Triple(Offset(frame.left, frame.bottom), 1f, -1f), Triple(Offset(frame.right, frame.bottom), -1f, -1f)
        )
        corners.forEach { (corner, sx, sy) ->
            drawLine(accent, corner, Offset(corner.x + sx * arm, corner.y), thick)
            drawLine(accent, corner, Offset(corner.x, corner.y + sy * arm), thick)
        }
        val bar = arm * 0.8f
        drawLine(accent, Offset(frame.center.x - bar / 2, frame.top), Offset(frame.center.x + bar / 2, frame.top), thick)
        drawLine(accent, Offset(frame.center.x - bar / 2, frame.bottom), Offset(frame.center.x + bar / 2, frame.bottom), thick)
        drawLine(accent, Offset(frame.left, frame.center.y - bar / 2), Offset(frame.left, frame.center.y + bar / 2), thick)
        drawLine(accent, Offset(frame.right, frame.center.y - bar / 2), Offset(frame.right, frame.center.y + bar / 2), thick)
    }
}

/** Which edge or corner of the crop rectangle is under [point], if any. */
private fun hitHandle(point: Offset, crop: CropState, side: Float, grab: Float): FrameHandle? {
    val l = crop.left * side
    val t = crop.top * side
    val r = crop.right * side
    val b = crop.bottom * side
    val nearLeft = abs(point.x - l) < grab
    val nearRight = abs(point.x - r) < grab
    val nearTop = abs(point.y - t) < grab
    val nearBottom = abs(point.y - b) < grab
    val insideX = point.x in (l - grab)..(r + grab)
    val insideY = point.y in (t - grab)..(b + grab)
    return when {
        nearLeft && nearTop -> FrameHandle.TOP_LEFT
        nearRight && nearTop -> FrameHandle.TOP_RIGHT
        nearLeft && nearBottom -> FrameHandle.BOTTOM_LEFT
        nearRight && nearBottom -> FrameHandle.BOTTOM_RIGHT
        nearLeft && insideY -> FrameHandle.LEFT
        nearRight && insideY -> FrameHandle.RIGHT
        nearTop && insideX -> FrameHandle.TOP
        nearBottom && insideX -> FrameHandle.BOTTOM
        else -> null
    }
}

@Composable
private fun BackgroundSurface(vm: StickerEditorViewModel) {
    val smart = vm.smart
    val smartMode = vm.bgMode == BgMode.SMART
    val cutout = vm.validCutout
    val crop = vm.settings.crop
    val cropped = remember(vm.original, crop) { vm.original?.cropped(crop) }
    val smartBase = if (smartMode) vm.smartBase() else null
    val shown = smartBase ?: cutout?.bitmap ?: cropped ?: return
    // Must not change while a stroke is drawn: every stroke swaps the cut-out bitmap, which would cancel the drag.
    val gestureKey: Any? = smartBase ?: cutout?.source ?: cropped
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var touch by remember { mutableStateOf<Offset?>(null) }
    val slop = with(LocalDensity.current) { 6.dp.toPx() }
    val scope = rememberCoroutineScope()
    val brushing = vm.bgMode == BgMode.BRUSH && cutout != null
    val accent = MaterialTheme.colorScheme.primary

    // Moving a slider or tapping only re-combines masks that are already stored, so this is quick.
    LaunchedEffect(smartMode, smart.taps.size, smart.size, smart.tolerance, smart.softness, smart.shift, smart.showResult) {
        if (smartMode) vm.refreshSmart()
    }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                }
        ) {
            // The removed part stays faintly visible, so it is clear what the brush can bring back.
            if (brushing && cutout != null) BitmapView(bitmap = cutout.source, modifier = Modifier.alpha(GHOST_ALPHA))
            if (smartMode && !smart.showResult) BitmapView(bitmap = shown)
            if (!smartMode) BitmapView(bitmap = shown, version = vm.cutoutVersion)
            if (smartMode) smart.preview?.let { BitmapView(bitmap = it) }
            if (smartMode) Canvas(modifier = Modifier.fillMaxSize()) {
                val fit = minOf(size.width / shown.width.toFloat(), size.height / shown.height.toFloat())
                val left = (size.width - shown.width * fit) / 2f
                val top = (size.height - shown.height * fit) / 2f
                smart.taps.forEach { tap ->
                    val center = Offset(left + tap.x * shown.width * fit, top + tap.y * shown.height * fit)
                    val tint = if (tap.add) Color(0xFF5EE08A) else Color(0xFFFF6B6B)
                    drawCircle(Color.Black, 9.dp.toPx() / zoom, center)
                    drawCircle(tint, 7.dp.toPx() / zoom, center)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(vm.bgMode, gestureKey) {
                    // Screen point to bitmap pixel, undoing the zoom and pan of the image layer above.
                    fun toBitmap(position: Offset): Offset {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val local = center + (position - center - pan) / zoom
                        // The bitmap is shown centered and fitted, so a cropped rectangle does not fill the view.
                        val fit = minOf(size.width / shown.width.toFloat(), size.height / shown.height.toFloat())
                        val shownW = shown.width * fit
                        val shownH = shown.height * fit
                        return Offset(
                            (local.x - (size.width - shownW) / 2f) / fit,
                            (local.y - (size.height - shownH) / 2f) / fit
                        )
                    }
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        var last = toBitmap(first.position)
                        var travelled = 0f
                        var stroking = false
                        var multi = false
                        touch = if (brushing) first.position else null
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                multi = true
                                touch = null
                                zoom = (zoom * event.calculateZoom()).coerceIn(1f, MAX_BRUSH_ZOOM)
                                val limit = Offset(size.width * (zoom - 1f) / 2f, size.height * (zoom - 1f) / 2f)
                                val moved = pan + event.calculatePan()
                                pan = Offset(moved.x.coerceIn(-limit.x, limit.x), moved.y.coerceIn(-limit.y, limit.y))
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1 && !multi) {
                                val change = pressed.first()
                                travelled += (change.position - change.previousPosition).getDistance()
                                if (brushing) {
                                    val point = toBitmap(change.position)
                                    touch = change.position
                                    if (!stroking && travelled > slop) {
                                        vm.beginStroke()
                                        stroking = true
                                    }
                                    if (stroking) {
                                        vm.brush(last.x, last.y, point.x, point.y, vm.brushRadius, vm.brushErase)
                                        last = point
                                    }
                                } else if (travelled > slop) {
                                    // A drag with one finger pans the zoomed picture.
                                    val moved = pan + (change.position - change.previousPosition)
                                    val limit = Offset(size.width * (zoom - 1f) / 2f, size.height * (zoom - 1f) / 2f)
                                    pan = Offset(moved.x.coerceIn(-limit.x, limit.x), moved.y.coerceIn(-limit.y, limit.y))
                                }
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })
                        if (!multi && travelled <= slop) {
                            if (brushing) {
                                vm.beginStroke()
                                vm.brush(last.x, last.y, last.x, last.y, vm.brushRadius, vm.brushErase)
                            } else if (smartMode && smart.status == SmartStatus.READY) {
                                val fx = last.x / shown.width
                                val fy = last.y / shown.height
                                if (fx in 0f..1f && fy in 0f..1f) scope.launch { vm.tapSmart(fx, fy) }
                            }
                        }
                        touch = null
                    }
                }
        )

        if (brushing && cutout != null) BrushCursor(vm = vm, source = cutout.source, zoom = zoom, touch = touch)

        if (smartMode) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.65f))
            ) {
                ViewToggle(stringResource(R.string.smart_view_selection), !smart.showResult, accent) { smart.showResult = false }
                ViewToggle(stringResource(R.string.smart_view_result), smart.showResult, accent) { smart.showResult = true }
            }
            if (smart.taps.isEmpty() && smart.status == SmartStatus.READY) CanvasChip(
                text = stringResource(R.string.smart_tap_hint),
                modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
            )
        } else if (brushing && zoom == 1f && touch == null) CanvasChip(
            text = stringResource(R.string.zoom_hint),
            modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
        )
    }
}

@Composable
private fun ViewToggle(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) = Text(
    text = label,
    style = MaterialTheme.typography.labelMedium,
    color = if (selected) Color.Black else Color.White.copy(alpha = 0.75f),
    modifier = Modifier
        .clip(RoundedCornerShape(50))
        .background(if (selected) accent else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 5.dp)
)

/** A ring the size of the brush, under the finger while painting and in the middle while the size is adjusted. */
@Composable
private fun BrushCursor(vm: StickerEditorViewModel, source: Bitmap, zoom: Float, touch: Offset?) {
    val at = touch
    if (at == null && !vm.brushAdjusting) return
    val tint = if (vm.brushErase) EraseTint else RestoreTint
    Canvas(modifier = Modifier.fillMaxSize()) {
        val fit = minOf(size.width / source.width.toFloat(), size.height / source.height.toFloat())
        val radius = vm.brushRadius * fit * zoom
        val center = at ?: Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color.Black.copy(alpha = 0.55f), radius + 1.dp.toPx(), center, style = Stroke(width = 4.dp.toPx()))
        drawCircle(tint, radius, center, style = Stroke(width = 2.dp.toPx()))
        drawCircle(tint.copy(alpha = 0.18f), radius, center)
        drawCircle(tint, 2.dp.toPx(), center)
    }
}

private val EraseTint = Color(0xFFFF6B6B)
private val RestoreTint = Color(0xFF5EE08A)
private const val GHOST_ALPHA = 0.28f
