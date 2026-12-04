package com.aybrkaknc.sticky.screens.sticker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import kotlin.math.roundToInt

/** Tools whose values are all shown at once as sliders, chips and swatches instead of only by dragging. */
internal val PanelTools = setOf(Tool.OUTLINE, Tool.SHADOW, Tool.ADJUST, Tool.FILTER)

private val PANEL_MAX_HEIGHT = 372.dp
private val LABEL_WIDTH = 128.dp
private val VALUE_WIDTH = 44.dp

/** Every parameter of the open tool, so nothing hides behind a swipe or a menu. */
@Composable
internal fun ParamPanel(vm: StickerEditorViewModel) = Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().heightIn(max = PANEL_MAX_HEIGHT).verticalScroll(rememberScrollState())
) {
    if ((vm.tool == Tool.OUTLINE || vm.tool == Tool.SHADOW) && vm.source == Source.IMAGE && vm.validCutout == null) CutoutNote(vm)
    vm.params.forEach { param ->
        when (param.kind) {
            ParamKind.NUMBER -> NumberRow(vm, param)
            ParamKind.CHOICE -> ChoiceRow(vm, param)
            ParamKind.COLOR -> {
                Text(text = stringResource(param.label), style = MaterialTheme.typography.labelMedium)
                ColorRow(vm, param)
            }
        }
    }
}

@Composable
private fun CutoutNote(vm: StickerEditorViewModel) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer)
        .padding(start = 12.dp, end = 4.dp)
) {
    Text(
        text = stringResource(R.string.effect_needs_cutout),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.weight(1f)
    )
    TextButton(
        onClick = {
            vm.applyTool()
            vm.openTool(Tool.BACKGROUND)
        }
    ) { Text(text = stringResource(R.string.effect_cut_out)) }
}

@Composable
private fun NumberRow(vm: StickerEditorViewModel, param: ToolParam) {
    val context = LocalContext.current
    val value = param.read(vm)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = stringResource(param.label), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(LABEL_WIDTH))
        Slider(
            value = value,
            onValueChange = { raw ->
                val snapped = ((raw / param.step).roundToInt() * param.step).coerceIn(param.range)
                if (snapped != value) param.write(vm, snapped)
            },
            onValueChangeFinished = vm::commit,
            valueRange = param.range,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = param.format(context, value),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(VALUE_WIDTH)
        )
    }
}

@Composable
private fun ChoiceRow(vm: StickerEditorViewModel, param: ToolParam) {
    val context = LocalContext.current
    val current = param.read(vm).roundToInt()
    val options = param.range.start.roundToInt()..param.range.endInclusive.roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = stringResource(param.label), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(LABEL_WIDTH))
        for (option in options) {
            val selected = option == current
            Text(
                text = param.format(context, option.toFloat()),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .border(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(50)
                    )
                    .clickable {
                        param.write(vm, option.toFloat())
                        vm.commit()
                    }
                    .padding(vertical = 6.dp)
            )
        }
    }
}
