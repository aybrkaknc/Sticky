package com.aybrkaknc.sticky.screens.sticker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.decorate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import com.aybrkaknc.sticky.ui.components.StickyButton
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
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
internal val PanelTools = setOf(Tool.FILTER)

private val PANEL_MAX_HEIGHT = 372.dp
private val LABEL_WIDTH = 128.dp
private val VALUE_WIDTH = 44.dp

/** Every parameter of the open tool, so nothing hides behind a swipe or a menu. */
@Composable
internal fun ParamPanel(vm: StickerEditorViewModel) = Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().heightIn(max = PANEL_MAX_HEIGHT).verticalScroll(rememberScrollState())
) {
    vm.params.forEach { param ->
        // The original look has nothing to fade in, so its strength slider would do nothing.
        if (vm.tool == Tool.FILTER && param.kind == ParamKind.NUMBER && vm.settings.decoration.filter == StickerFilter.ORIGINAL) {
            return@forEach
        }
        when (param.kind) {
            ParamKind.NUMBER -> NumberRow(vm, param)
            ParamKind.CHOICE -> if (vm.tool == Tool.FILTER) LookStrip(vm, param) else ChoiceRow(vm, param)
            ParamKind.COLOR -> {
                Text(text = stringResource(param.label), style = MaterialTheme.typography.labelMedium)
                ColorRow(vm, param)
            }
        }
    }
}

@Composable
internal fun CutoutNote(vm: StickerEditorViewModel) = Row(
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
    StickyTextButton(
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
    val bipolar = param.range.start < 0f
    // A double tap on the label or the number puts a slider back to its neutral value.
    val reset = param.resetTo?.let { neutral ->
        Modifier.pointerInput(neutral) {
            detectTapGestures(onDoubleTap = {
                param.write(vm, neutral)
                vm.commit()
            })
        }
    } ?: Modifier
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(param.label),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(LABEL_WIDTH).then(reset)
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
            if (bipolar) CenteredTrack(value, param.range)
            Slider(
                value = value,
                onValueChange = { raw: Float ->
                    val snapped = ((raw / param.step).roundToInt() * param.step).coerceIn(param.range)
                    if (snapped != value) param.write(vm, snapped)
                },
                onValueChangeFinished = vm::commit,
                valueRange = param.range,
                colors = if (bipolar) SliderDefaults.colors(
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                ) else SliderDefaults.colors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = param.format(context, value),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(VALUE_WIDTH).then(reset)
        )
    }
}

/** A track drawn under the slider that fills from the middle, so the sign of a two-way slider shows at a glance. */
@Composable
private fun CenteredTrack(value: Float, range: ClosedFloatingPointRange<Float>) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = Modifier.fillMaxWidth().height(TRACK_HEIGHT)) {
        val position = (value - range.start) / (range.endInclusive - range.start)
        val middle = (0f - range.start) / (range.endInclusive - range.start)
        val corner = CornerRadius(size.height / 2f)
        drawRoundRect(inactive, cornerRadius = corner)
        val from = minOf(position, middle) * size.width
        val to = maxOf(position, middle) * size.width
        drawRoundRect(active, topLeft = Offset(from, 0f), size = Size(to - from, size.height), cornerRadius = corner)
    }
}

private val TRACK_HEIGHT = 16.dp

private class LookEntry(
    val label: Int,
    val preview: Decoration,
    val isStyle: Boolean,
    val matches: (Decoration) -> Boolean,
    val apply: (StickerEditorViewModel) -> Unit
)

/**
 * One row of looks: the plain picture, the ready-made styles (filter, outline and shadow together) and the colour
 * filters (colour only). Each shows a small preview of the sticker itself.
 */
@Composable
private fun LookStrip(vm: StickerEditorViewModel, param: ToolParam) {
    val entries = remember {
        listOf(
            LookEntry(R.string.filter_original, Decoration(), false, { it.filter == StickerFilter.ORIGINAL }) {
                it.applyLook(Look(R.string.filter_original, Decoration()))
            }
        ) + Looks.map { look ->
            LookEntry(
                look.label, look.decoration, true,
                {
                    it.filter == look.decoration.filter && it.outlineWidth == look.decoration.outlineWidth &&
                        it.shadowBlur == look.decoration.shadowBlur
                }
            ) { it.applyLook(look) }
        } + StickerFilter.entries.filter { it != StickerFilter.ORIGINAL }.map { filter ->
            LookEntry(filterName(filter), Decoration(filter = filter), false, { it.filter == filter }) {
                param.write(it, filter.ordinal.toFloat())
            }
        }
    }
    val thumbs by produceState<List<Bitmap?>>(
        initialValue = emptyList(),
        vm.source, vm.original, vm.settings.crop, vm.cutout, vm.cutoutVersion
    ) {
        value = withContext(Dispatchers.Default) {
            val base = vm.base()?.let { Bitmap.createScaledBitmap(it, FILTER_THUMB_SIZE, FILTER_THUMB_SIZE, true) }
            entries.map { entry -> base?.decorate(entry.preview) }
        }
    }
    val current = vm.settings.decoration
    val selected = entries.indexOfFirst { it.isStyle && it.matches(current) }.takeIf { it >= 0 }
        ?: entries.indexOfFirst { !it.isStyle && it.matches(current) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(entries) { index, entry ->
            ThumbItem(thumbs.getOrNull(index), stringResource(entry.label), index == selected) {
                entry.apply(vm)
                vm.commit()
            }
        }
    }
}

@Composable
private fun ThumbItem(thumb: Bitmap?, label: String, selected: Boolean, onClick: () -> Unit) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(2.dp)
) {
    Box(
        modifier = Modifier
            .size(FILTER_THUMB_DP)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .border(
                if (selected) 2.dp else 0.dp,
                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
    ) {
        thumb?.let { Image(it.asImageBitmap(), contentDescription = null) }
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1
    )
}

private const val FILTER_THUMB_SIZE = 160
private val FILTER_THUMB_DP = 64.dp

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
