package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.ui.components.StickerEmojiPicker
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.ui.components.ColorPickerDialog
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.ToolBarButton
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.stickers.decorate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LOOK_THUMB_SIZE = 200
private val STRIP_ITEM_WIDTH = 84.dp
private const val MAX_TEXT_LINES = 3


@Suppress("ViewModelForwarding")
@Composable
fun EditorTopBar(
    vm: StickerEditorViewModel,
    onBack: () -> Unit,
    onOpenEdits: () -> Unit,
    onNewImage: () -> Unit,
    modifier: Modifier = Modifier
) = Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    val tool = vm.tool

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        if (tool != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::cancelTool) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                Text(text = stringResource(tool.label), style = StickyType.B2)
            }
            CompareButton(vm)
            return@Row
        }
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = vm.undoCount > 0, onClick = vm::undo) {
                Icon(painterResource(R.drawable.ic_undo), contentDescription = stringResource(R.string.undo))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = vm.source != null, onClick = onOpenEdits)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (vm.source != null) 1f else 0.38f)
                Icon(painterResource(R.drawable.ic_layers), contentDescription = null, tint = tint)
                Text(text = stringResource(R.string.edits), style = MaterialTheme.typography.labelSmall, color = tint)
            }
            IconButton(enabled = vm.redoCount > 0, onClick = vm::redo) {
                Icon(painterResource(R.drawable.ic_redo), contentDescription = stringResource(R.string.redo))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompareButton(vm)
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = stringResource(R.string.more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_new_image)) },
                        onClick = {
                            menuOpen = false
                            onNewImage()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.use_text)) },
                        onClick = {
                            menuOpen = false
                            vm.startText()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_reset)) },
                        enabled = vm.source != null,
                        onClick = {
                            menuOpen = false
                            vm.resetEdits()
                        }
                    )
                }
            }
        }
    }
}

/** Hold to see the original picture. */
@Composable
private fun CompareButton(vm: StickerEditorViewModel) = Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
        .size(48.dp)
        .pointerInput(vm.source) {
            if (vm.source != Source.IMAGE) return@pointerInput
            detectTapGestures(onPress = {
                vm.comparing = true
                tryAwaitRelease()
                vm.comparing = false
            })
        }
) {
    Icon(
        painter = painterResource(R.drawable.ic_compare),
        contentDescription = stringResource(R.string.compare),
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (vm.source == Source.IMAGE) 1f else 0.3f)
    )
}

/** Tool strip or looks strip, plus the three tabs. */
@Composable
fun EditorBottomBar(
    vm: StickerEditorViewModel,
    onOpenGrid: () -> Unit,
    onOpenSave: () -> Unit,
    modifier: Modifier = Modifier
) = Surface(color = MaterialTheme.colorScheme.surface, modifier = modifier) {
    Column(modifier = Modifier.navigationBarsPadding()) {
        // A wheel: the strip snaps so one item always rests on the centre line, right above the arrow.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sidePadding = (maxWidth - STRIP_ITEM_WIDTH) / 2
            val stripState = rememberLazyListState()
            val lookThumbs = if (vm.tab == MainTab.LOOKS) rememberLookThumbs(vm) else emptyList()
            LaunchedEffect(vm.tab) {
                val first = if (vm.tab == MainTab.TOOLS) vm.tools.indexOf(Tool.TEXT).coerceAtLeast(0) else 0
                stripState.scrollToItem(first)
            }
            LazyRow(
                state = stripState,
                flingBehavior = rememberSnapFlingBehavior(stripState, SnapPosition.Center),
                contentPadding = PaddingValues(horizontal = sidePadding, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (vm.tab == MainTab.LOOKS) {
                    val thumbs = lookThumbs
                    itemsIndexed(Looks) { index, look -> LookItem(vm, look, thumbs.getOrNull(index)) }
                } else {
                    items(vm.tools) { ToolItem(vm, it) }
                }
            }
        }
        // Three equal cells, each label centred in its own cell; Tools lands on the centre line.
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TabLabel(
                    text = stringResource(R.string.tab_looks),
                    selected = vm.tab == MainTab.LOOKS,
                    onClick = { vm.tab = MainTab.LOOKS }
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_up),
                    contentDescription = stringResource(R.string.tab_tools),
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(enabled = vm.source != null, onClick = onOpenGrid)
                )
                TabLabel(
                    text = stringResource(R.string.tab_tools),
                    selected = vm.tab == MainTab.TOOLS,
                    onClick = { vm.tab = MainTab.TOOLS }
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TabLabel(
                    text = stringResource(R.string.tab_save),
                    selected = false,
                    enabled = vm.source != null,
                    onClick = onOpenSave
                )
            }
        }
    }
}

@Composable
private fun TabLabel(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        selected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    },
    textAlign = TextAlign.Center,
    modifier = modifier
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)
)

@Composable
fun ToolItem(vm: StickerEditorViewModel, tool: Tool, modifier: Modifier = Modifier, afterClick: () -> Unit = {}) {
    val enabled = vm.source != null
    val tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(min = STRIP_ITEM_WIDTH)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) {
                vm.openTool(tool)
                afterClick()
            }
            .padding(vertical = 6.dp)
    ) {
        Box {
            Icon(painterResource(tool.icon), contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            if (vm.isApplied(tool)) Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = stringResource(tool.label), style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@Composable
private fun rememberLookThumbs(vm: StickerEditorViewModel): List<Bitmap?> {
    val thumbs by produceState<List<Bitmap?>>(
        initialValue = emptyList(),
        vm.source, vm.original, vm.settings.crop, vm.cutout, vm.cutoutVersion, vm.settings.text, vm.settings.decoration.text
    ) {
        value = withContext(Dispatchers.Default) {
            val base = vm.base()?.let { Bitmap.createScaledBitmap(it, LOOK_THUMB_SIZE, LOOK_THUMB_SIZE, true) }
            Looks.map { look ->
                base?.decorate(vm.decorationFor(look.decoration.copy(text = vm.settings.decoration.text)))
            }
        }
    }
    return thumbs
}

@Composable
private fun LookItem(vm: StickerEditorViewModel, look: Look, thumb: Bitmap?) {
    val current = vm.settings.decoration
    val active = current.filter == look.decoration.filter &&
        current.outlineWidth == look.decoration.outlineWidth &&
        current.shadowBlur == look.decoration.shadowBlur
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = STRIP_ITEM_WIDTH)
            .clickable(enabled = vm.source != null) { vm.applyLook(look) }
            .padding(vertical = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(
                    if (active) 2.dp else 0.dp,
                    if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    RoundedCornerShape(10.dp)
                )
        ) {
            thumb?.let { Image(it.asImageBitmap(), contentDescription = null) }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = stringResource(look.label), style = MaterialTheme.typography.labelMedium)
    }
}

/** Cancel, parameter menu and apply, shown while a tool is open. */
@Composable
fun ToolBar(vm: StickerEditorViewModel, snackbar: SnackbarHostState, modifier: Modifier = Modifier) = Surface(
    color = MaterialTheme.colorScheme.surface,
    modifier = modifier
) {
    val context = LocalContext.current
    val params = vm.params
    val current = params.getOrNull(vm.paramIndex)
    var menuOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        ToolBarButton(
            icon = rememberVectorPainter(Icons.Filled.Close),
            label = stringResource(R.string.cancel),
            enabled = vm.toolChanged,
            onClick = vm::resetTool
        )
        if (vm.tool == Tool.BACKGROUND) {
            BackgroundModes(vm, snackbar)
        } else if (params.isNotEmpty()) Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { menuOpen = true }.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(R.string.params), modifier = Modifier.size(26.dp))
                if (current != null) Text(text = stringResource(current.label), style = MaterialTheme.typography.labelMedium)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                params.forEachIndexed { index, param ->
                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(text = stringResource(param.label), modifier = Modifier.widthIn(min = 120.dp))
                                Text(text = param.format(context, param.read(vm)), color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            menuOpen = false
                            vm.selectParam(index)
                            vm.showPopup(param, context)
                        }
                    )
                }
            }
        }
        ToolBarButton(
            icon = rememberVectorPainter(Icons.Filled.Check),
            label = stringResource(R.string.apply),
            accent = true,
            enabled = vm.toolChanged,
            onClick = {
                scope.launch {
                    if (vm.bgMode == BgMode.SMART && vm.smart.hasSelection) vm.commitSmart()
                    vm.applyTool()
                }
            }
        )
    }
}

/** Extra controls above the tool bar: text field, color swatches, model card. */
@Suppress("ViewModelForwarding")
@Composable
fun ToolExtras(vm: StickerEditorViewModel, snackbar: SnackbarHostState, modifier: Modifier = Modifier) = Column(
    modifier = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(start = 16.dp, end = 16.dp, top = 18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
) {
    val tool = vm.tool
    if (tool == Tool.BACKGROUND) BackgroundExtras(vm, snackbar)
    if (tool == Tool.CROP) CropRatioRow(vm)
    if (tool == Tool.TEXT) {
        val text = if (vm.source == Source.TEXT) vm.settings.text.text else vm.settings.decoration.text
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        var showEmoji by remember { mutableStateOf(false) }
        val focusManager = LocalFocusManager.current
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                vm.change(live = true) {
                    if (vm.source == Source.TEXT) it.copy(text = it.text.copy(text = value))
                    else it.copy(decoration = it.decoration.copy(text = value))
                }
            },
            label = { Text(text = stringResource(R.string.text)) },
            maxLines = MAX_TEXT_LINES,
            trailingIcon = {
                IconButton(onClick = {
                    showEmoji = !showEmoji
                    if (showEmoji) focusManager.clearFocus() else runCatching { focus.requestFocus() }
                }) { Text(text = "😀", fontSize = 22.sp) }
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { if (it.isFocused) showEmoji = false }
        )
        if (showEmoji) {
            StickerEmojiPicker(onPicked = { picked ->
                vm.change(live = true) {
                    if (vm.source == Source.TEXT) it.copy(text = it.text.copy(text = it.text.text + picked))
                    else it.copy(decoration = it.decoration.copy(text = it.decoration.text + picked))
                }
            })
        }
    }
    if (tool in PanelTools) ParamPanel(vm) else {
        val param = vm.params.getOrNull(vm.paramIndex)
        if (param?.kind == ParamKind.COLOR) ColorRow(vm, param)
    }
    Spacer(modifier = Modifier.height(2.dp))
}

private val CropRatios = listOf(0f, 1f, 4f / 3f, 3f / 4f, 16f / 9f, 9f / 16f)
private val CropRatioLabels = listOf(null, "1:1", "4:3", "3:4", "16:9", "9:16")

/** Fixed crop shapes as small icons; the first one releases the lock. */
@Composable
private fun CropRatioRow(vm: StickerEditorViewModel) = Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth()
) {
    val current = vm.settings.crop.aspect
    CropRatios.forEachIndexed { index, ratio ->
        val selected = abs(current - ratio) < RATIO_EPSILON
        val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { vm.change { it.copy(crop = it.crop.withAspect(ratio)) } }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                if (ratio == 0f) Canvas(modifier = Modifier.size(26.dp)) {
                    drawRoundRect(
                        color = tint,
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f)))
                    )
                } else {
                    val w = if (ratio >= 1f) 28.dp else (28f * ratio).dp
                    val h = if (ratio >= 1f) (28f / ratio).dp else 28.dp
                    Box(modifier = Modifier.size(w, h).border(2.dp, tint, RoundedCornerShape(3.dp)))
                }
            }
            Text(
                text = CropRatioLabels[index] ?: stringResource(R.string.crop_free),
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

private const val RATIO_EPSILON = 0.01f

@Composable
internal fun ColorRow(vm: StickerEditorViewModel, param: ToolParam) {
    var picking by remember { mutableStateOf(false) }
    val current = param.readColor?.invoke(vm) ?: Palette[param.read(vm).roundToInt().coerceIn(Palette.indices)]
    val custom = current !in Palette

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Palette.forEachIndexed { index, color ->
            Swatch(
                color = Color(color),
                selected = color == current,
                description = null,
                onClick = { param.write(vm, index.toFloat()) }
            )
        }
        Swatch(
            color = if (custom) Color(current) else Color.Transparent,
            selected = custom,
            description = stringResource(R.string.color_custom),
            onClick = { picking = true },
            rainbow = !custom
        )
    }
    if (picking) ColorPickerDialog(
        initialColor = Color(current),
        setColor = { param.writeColor?.invoke(vm, it.copy(alpha = 1f).toArgb()) },
        onDismiss = { picking = false }
    )
}

@Composable
private fun Swatch(
    color: Color,
    selected: Boolean,
    description: String?,
    onClick: () -> Unit,
    rainbow: Boolean = false
) = Box(
    modifier = Modifier
        .size(30.dp)
        .clip(CircleShape)
        .then(
            if (rainbow) Modifier.background(Brush.sweepGradient(RainbowColors)) else Modifier.background(color)
        )
        .border(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            CircleShape
        )
        .semantics { if (description != null) contentDescription = description }
        .clickable(onClick = onClick)
)

private val RainbowColors = listOf(
    Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
)

@Composable
internal fun BrushControls(vm: StickerEditorViewModel) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        StickyButton(
            text = stringResource(R.string.brush_erase),
            onClick = { vm.brushErase = true },
            secondary = !vm.brushErase,
            modifier = Modifier.weight(1f)
        )
        StickyButton(
            text = stringResource(R.string.brush_restore),
            onClick = { vm.brushErase = false },
            secondary = vm.brushErase,
            modifier = Modifier.weight(1f)
        )
    }
    BrushSlider(
        label = stringResource(R.string.brush_size),
        value = vm.brushRadius,
        range = BRUSH_MIN..BRUSH_MAX,
        text = vm.brushRadius.roundToInt().toString(),
        vm = vm,
        onChange = { vm.brushRadius = it }
    )
    BrushSlider(
        label = stringResource(R.string.brush_softness),
        value = vm.brushSoftness,
        range = 0f..1f,
        text = "${(vm.brushSoftness * 100).roundToInt()}%",
        vm = vm,
        onChange = { vm.brushSoftness = it }
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(enabled = vm.strokeCount > 0, onClick = vm::undoStroke) {
            Text(text = stringResource(R.string.brush_undo))
        }
        TextButton(onClick = vm::discardCutout) { Text(text = stringResource(R.string.bg_retry)) }
    }
}

@Composable
private fun BrushSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    text: String,
    vm: StickerEditorViewModel,
    onChange: (Float) -> Unit
) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(text = label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(SLIDER_LABEL_WIDTH))
    Slider(
        value = value,
        onValueChange = {
            vm.brushAdjusting = true
            onChange(it)
        },
        onValueChangeFinished = { vm.brushAdjusting = false },
        valueRange = range,
        modifier = Modifier.weight(1f)
    )
    Text(text = text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(SLIDER_VALUE_WIDTH), textAlign = TextAlign.End)
}

private const val BRUSH_MIN = 8f
private const val BRUSH_MAX = 160f
private val SLIDER_LABEL_WIDTH = 96.dp
private val SLIDER_VALUE_WIDTH = 40.dp
