package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.stickers.decorate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val LOOK_THUMB_SIZE = 200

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
            Text(
                text = stringResource(tool.label),
                style = StickyType.B2,
                modifier = Modifier.padding(start = 12.dp)
            )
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
        val stripScroll = rememberScrollState()
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(stripScroll)
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            ) {
                if (vm.tab == MainTab.LOOKS) LooksStrip(vm) else vm.tools.forEach { ToolItem(vm, it) }
            }
            if (stripScroll.canScrollForward) Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(36.dp)
                    .height(84.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface)
                        )
                    )
            )
        }
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
            TabLabel(
                text = stringResource(R.string.tab_looks),
                selected = vm.tab == MainTab.LOOKS,
                onClick = { vm.tab = MainTab.LOOKS },
                modifier = Modifier.weight(1f)
            )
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
            .widthIn(min = 84.dp)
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
private fun LooksStrip(vm: StickerEditorViewModel) {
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
    val current = vm.settings.decoration

    Looks.forEachIndexed { index, look ->
        val active = current.filter == look.decoration.filter &&
            current.outlineWidth == look.decoration.outlineWidth &&
            current.shadowBlur == look.decoration.shadowBlur
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 84.dp)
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
                thumbs.getOrNull(index)?.let { Image(it.asImageBitmap(), contentDescription = null) }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = stringResource(look.label), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Cancel, parameter menu and apply, shown while a tool is open. */
@Composable
fun ToolBar(vm: StickerEditorViewModel, modifier: Modifier = Modifier) = Surface(
    color = MaterialTheme.colorScheme.surface,
    modifier = modifier
) {
    val context = LocalContext.current
    val params = vm.params
    val current = params.getOrNull(vm.paramIndex)
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        IconButton(onClick = vm::cancelTool, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel), modifier = Modifier.size(28.dp))
        }
        Box {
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
        IconButton(onClick = vm::applyTool, modifier = Modifier.size(52.dp)) {
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.apply),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/** Extra controls above the tool bar: text field, color swatches, model card. */
@Suppress("ViewModelForwarding")
@Composable
fun ToolExtras(vm: StickerEditorViewModel, snackbar: SnackbarHostState, modifier: Modifier = Modifier) = Column(
    modifier = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
) {
    val tool = vm.tool
    if (tool == Tool.BACKGROUND) BackgroundCard(vm, snackbar)
    if (tool == Tool.TEXT) {
        val text = if (vm.source == Source.TEXT) vm.settings.text.text else vm.settings.decoration.text
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                vm.change(live = true) {
                    if (vm.source == Source.TEXT) it.copy(text = it.text.copy(text = value))
                    else it.copy(decoration = it.decoration.copy(text = value))
                }
            },
            label = { Text(text = stringResource(R.string.text)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
    val param = vm.params.getOrNull(vm.paramIndex)
    if (param?.kind == ParamKind.COLOR) Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth()
    ) {
        val selected = param.read(vm).roundToInt()
        Palette.forEachIndexed { index, color ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(Color(color), CircleShape)
                    .border(
                        if (index == selected) 2.dp else 1.dp,
                        if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape
                    )
                    .clickable { param.write(vm, index.toFloat()) }
            )
        }
    }
    Spacer(modifier = Modifier.height(2.dp))
}

@Composable
private fun BackgroundCard(vm: StickerEditorViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var modelReady by remember { mutableStateOf(BackgroundModel.isReady(context)) }
    var running by remember { mutableStateOf(false) }
    val progress = vm.modelProgress

    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                !modelReady && progress != null -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = stringResource(R.string.model_downloading), style = MaterialTheme.typography.titleSmall)
                        Text(text = "${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }

                !modelReady -> {
                    Text(text = stringResource(R.string.model_not_downloaded), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.model_not_downloaded_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StickyButton(text = stringResource(R.string.model_download), onClick = {
                        scope.launch {
                            if (vm.downloadModel(context)) modelReady = true
                            else snackbar.showSnackbar(context.getString(R.string.model_download_failed))
                        }
                    })
                }

                vm.validCutout == null -> {
                    Text(
                        text = stringResource(if (vm.backgroundStale) R.string.bg_stale else R.string.model_ready),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = stringResource(R.string.model_ready_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StickyButton(
                        text = stringResource(if (vm.backgroundStale) R.string.bg_reapply else R.string.remove_background),
                        enabled = !running,
                        onClick = {
                            scope.launch {
                                running = true
                                val ok = vm.removeBackground(context)
                                running = false
                                if (!ok) snackbar.showSnackbar(context.getString(R.string.error_background_failed))
                            }
                        }
                    )
                }

                else -> {
                    Text(text = stringResource(R.string.bg_removed), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.bg_removed_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        TextButton(enabled = vm.strokeCount > 0, onClick = vm::undoStroke) {
                            Text(text = stringResource(R.string.brush_undo))
                        }
                        TextButton(onClick = vm::discardCutout) { Text(text = stringResource(R.string.bg_retry)) }
                    }
                }
            }
        }
    }
}
