package com.aybrkaknc.sticky.screens.sticker

import com.aybrkaknc.sticky.ui.components.StickyProgress
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.stickers.background.SamModel
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.ToolBarButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val MAX_TOLERANCE = 100f
private const val MAX_SOFTNESS = 40f
private const val MAX_SHIFT = 20f
private val LABEL_WIDTH = 86.dp
private val VALUE_WIDTH = 44.dp

/** Runs the automatic removal and, when it works, moves to the brush for the edges. */
private suspend fun runAutoRemoval(vm: StickerEditorViewModel, context: Context, snackbar: SnackbarHostState) {
    vm.smart.reset()
    vm.bgMode = BgMode.NONE
    if (vm.removeBackground(context)) vm.bgMode = BgMode.BRUSH
    else snackbar.showSnackbar(context.getString(R.string.error_background_failed))
}

/** The panel above the tool bar for the current background mode: download, smart selection or brush settings. */
@Suppress("ModifierMissing") // Emits nothing in some modes, so there is no single root to modify.
@Composable
fun BackgroundExtras(vm: StickerEditorViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var download by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(vm.smart.notice) {
        vm.smart.notice?.let {
            snackbar.showSnackbar(context.getString(it))
            vm.smart.notice = null
        }
    }

    val need = vm.bgNeed
    when {
        need != null -> DownloadPanel(
            need = need,
            progress = if (need == BgNeed.AUTO) vm.modelProgress else vm.samProgress,
            onDownload = {
                download = scope.launch {
                    val ok = if (need == BgNeed.AUTO) vm.downloadModel(context) else vm.downloadSam(context)
                    if (ok) {
                        vm.bgNeed = null
                        if (need == BgNeed.AUTO) runAutoRemoval(vm, context, snackbar) else vm.startSmart(context)
                    } else snackbar.showSnackbar(context.getString(R.string.model_download_failed))
                }
            },
            onCancel = {
                download?.cancel()
                vm.bgNeed = null
            }
        )

        vm.bgMode == BgMode.SMART -> SmartPanel(vm)
        vm.bgMode == BgMode.BRUSH -> Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(modifier = Modifier.padding(12.dp)) { BrushControls(vm) }
        }

        else -> Unit
    }
}

/** Auto, smart selection and brush as three items for the middle of the tool bar. */
@Composable
fun BackgroundModes(vm: StickerEditorViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy = vm.removing || vm.smart.status == SmartStatus.PREPARING

    ToolBarButton(
        icon = painterResource(R.drawable.ic_background),
        label = stringResource(R.string.tool_auto),
        selected = false,
        enabled = !busy,
        onClick = {
            if (BackgroundModel.isReady(context)) scope.launch { runAutoRemoval(vm, context, snackbar) } else vm.bgNeed = BgNeed.AUTO
        }
    )
    ToolBarButton(
        icon = painterResource(R.drawable.ic_select),
        label = stringResource(R.string.tool_smart),
        selected = vm.bgMode == BgMode.SMART,
        enabled = !busy,
        onClick = {
            if (SamModel.isReady(context)) {
                vm.bgNeed = null
                scope.launch { vm.startSmart(context) }
            } else vm.bgNeed = BgNeed.SMART
        }
    )
    ToolBarButton(
        icon = painterResource(R.drawable.ic_brush),
        label = stringResource(R.string.tool_brush),
        selected = vm.bgMode == BgMode.BRUSH,
        enabled = !busy,
        onClick = {
            scope.launch {
                if (vm.smart.hasSelection) vm.commitSmart()
                if (vm.validCutout == null) vm.startManualCutout()
                vm.bgNeed = null
                vm.bgMode = BgMode.BRUSH
            }
        }
    )
}

@Composable
private fun DownloadPanel(
    need: BgNeed,
    progress: Float?,
    onDownload: () -> Unit,
    onCancel: () -> Unit
) = Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (progress != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = stringResource(R.string.model_downloading), style = MaterialTheme.typography.titleSmall)
                Text(text = "${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            }
            StickyProgress(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else {
            val mb = if (need == BgNeed.AUTO) AUTO_MB else SamModel.sizeMb
            Text(
                text = stringResource(if (need == BgNeed.AUTO) R.string.model_need_auto else R.string.model_need_smart, mb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            StickyButton(
                text = stringResource(R.string.model_cancel),
                onClick = onCancel,
                secondary = true,
                modifier = Modifier.weight(1f)
            )
            if (progress == null) StickyButton(
                text = stringResource(R.string.model_download),
                onClick = onDownload,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private const val AUTO_MB = 88
private val PANEL_MAX_HEIGHT = 260.dp

@Composable
private fun SmartPanel(vm: StickerEditorViewModel) {
    val smart = vm.smart
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = PANEL_MAX_HEIGHT)
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            if (smart.slow && !smart.advanced) Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
                    .padding(8.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.width(18.dp))
                Text(text = stringResource(R.string.smart_slow), style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                SizeChip(R.string.smart_part, smart.size == SmartSize.PART) { smart.size = SmartSize.PART }
                SizeChip(R.string.smart_object, smart.size == SmartSize.OBJECT) { smart.size = SmartSize.OBJECT }
                SizeChip(R.string.smart_whole, smart.size == SmartSize.WHOLE) { smart.size = SmartSize.WHOLE }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StickyButton(
                    text = stringResource(R.string.smart_add),
                    onClick = { smart.adding = true },
                    secondary = !smart.adding,
                    modifier = Modifier.weight(1f)
                )
                StickyButton(
                    text = stringResource(R.string.smart_subtract),
                    onClick = { smart.adding = false },
                    secondary = smart.adding,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StickyTextButton(onClick = { smart.advanced = !smart.advanced }) {
                    Text(text = stringResource(R.string.smart_advanced) + if (smart.advanced) "  ▴" else "  ▾")
                }
                Row {
                    StickyTextButton(enabled = smart.taps.isNotEmpty(), onClick = smart::undo) {
                        Text(text = stringResource(R.string.brush_undo))
                    }
                    StickyTextButton(enabled = smart.taps.isNotEmpty(), onClick = smart::reset) {
                        Text(text = stringResource(R.string.smart_reset))
                    }
                }
            }

            if (smart.advanced) {
                PanelSlider(
                    label = stringResource(R.string.smart_tolerance),
                    help = stringResource(R.string.smart_tolerance_help),
                    value = smart.tolerance.toFloat(),
                    range = 0f..MAX_TOLERANCE,
                    text = smart.tolerance.toString()
                ) { smart.tolerance = it.roundToInt() }
                PanelSlider(
                    label = stringResource(R.string.smart_softness),
                    help = stringResource(R.string.smart_softness_help),
                    value = smart.softness.toFloat(),
                    range = 0f..MAX_SOFTNESS,
                    text = "${smart.softness} px"
                ) { smart.softness = it.roundToInt() }
                PanelSlider(
                    label = stringResource(R.string.smart_shift),
                    help = stringResource(R.string.smart_shift_help),
                    value = smart.shift.toFloat(),
                    range = -MAX_SHIFT..MAX_SHIFT,
                    text = "${if (smart.shift > 0) "+" else ""}${smart.shift} px"
                ) { smart.shift = it.roundToInt() }
                StickyTextButton(onClick = smart::restoreDefaults, modifier = Modifier.align(Alignment.End)) {
                    Text(text = stringResource(R.string.smart_defaults))
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SizeChip(label: Int, selected: Boolean, onClick: () -> Unit) = Text(
    text = stringResource(label),
    style = MaterialTheme.typography.labelMedium,
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center,
    modifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(50))
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
        .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
)

@Composable
private fun PanelSlider(
    label: String,
    help: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    text: String,
    onChange: (Float) -> Unit
) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Column(modifier = Modifier.width(LABEL_WIDTH)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Text(text = help, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.End,
        modifier = Modifier.width(VALUE_WIDTH)
    )
}
