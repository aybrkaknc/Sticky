package com.aybrkaknc.sticky.screens.gif

import androidx.compose.foundation.layout.ColumnScope
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.ui.components.StickyButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.screens.sticker.Palette
import com.aybrkaknc.sticky.screens.sticker.filterName
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.animated.ClipFrame
import kotlin.math.roundToInt

private const val MAX_ZOOM = 4f
private const val MIN_ZOOM = 0.3f

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    shown: String,
    vm: GifEditorViewModel,
    onChange: (Float) -> Unit
) = Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(text = shown, style = MaterialTheme.typography.bodySmall)
    }
    Slider(
        value = value.coerceIn(range),
        onValueChange = onChange,
        onValueChangeFinished = vm::endLive,
        valueRange = range
    )
}

@Composable
fun GifToolPanel(vm: GifEditorViewModel, edit: GifEdit, modifier: Modifier = Modifier) = Column(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    when (vm.tool) {
        GifTool.CROP -> CropPanel(vm, edit)
        GifTool.FRAMES -> FramesPanel(vm, edit)
        GifTool.SPEED -> SpeedPanel(vm, edit)
        GifTool.TEXT -> TextPanel(vm, edit)
        GifTool.FILTER -> FilterPanel(vm, edit)
        GifTool.ADJUST -> AdjustPanel(vm, edit)
        GifTool.QUALITY -> QualityPanel(vm, edit)
        GifTool.RANGE -> Unit
        null -> Unit
    }
}

@Composable
private fun ColumnScope.CropPanel(vm: GifEditorViewModel, edit: GifEdit) {
    Text(
        text = stringResource(R.string.gif_crop_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    LabeledSlider(
        label = stringResource(R.string.crop_zoom),
        value = edit.crop.multiplier,
        range = MIN_ZOOM..MAX_ZOOM,
        shown = "%.2f×".format(edit.crop.multiplier),
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(crop = it.crop.copy(multiplier = v)) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
        StickyButton(
            text = stringResource(R.string.gif_rotate),
            onClick = { vm.change { it.copy(crop = it.crop.copy(turns = (it.crop.turns + 1) % 4)) } },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(1f)
        )
        StickyButton(
            text = stringResource(R.string.gif_mirror),
            onClick = { vm.change { it.copy(crop = it.crop.copy(mirror = !it.crop.mirror)) } },
            secondary = true,
            compact = true,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun GifEdit.deleteAt(index: Int): GifEdit {
    if (frames.size <= 1) return this
    val list = frames.toMutableList().apply { removeAt(index) }
    return withFrames(
        list,
        start = if (index < trimStart) trimStart - 1 else trimStart,
        end = if (index <= trimEnd) trimEnd - 1 else trimEnd
    )
}

private fun GifEdit.duplicateAt(index: Int): GifEdit {
    if (frames.size >= com.aybrkaknc.sticky.stickers.animated.CLIP_MAX_FRAMES) return this
    val list = frames.toMutableList().apply { add(index + 1, frames[index]) }
    return withFrames(
        list,
        start = if (index < trimStart) trimStart + 1 else trimStart,
        end = if (index <= trimEnd) trimEnd + 1 else trimEnd
    )
}

private fun GifEdit.swap(index: Int, other: Int): GifEdit {
    if (other !in frames.indices) return this
    val list = frames.toMutableList().apply {
        val moved = removeAt(index)
        add(other, moved)
    }
    return withFrames(list)
}

private fun GifEdit.reversed(): GifEdit {
    val last = frames.lastIndex
    return withFrames(frames.reversed(), start = last - trimEnd, end = last - trimStart)
}

private fun GifEdit.boomerang(): GifEdit {
    val forward = active
    val back = forward.drop(1).dropLast(1).reversed()
    val list = (forward + back).take(com.aybrkaknc.sticky.stickers.animated.CLIP_MAX_FRAMES)
    return withFrames(list, start = 0, end = list.lastIndex)
}

private fun GifEdit.dropHalf(): GifEdit {
    val list = active.filterIndexed { i, _ -> i % 2 == 0 }.map { ClipFrame(it.id, it.durationMs * 2) }
    return withFrames(list, start = 0, end = list.lastIndex)
}

@Composable
private fun ColumnScope.FramesPanel(vm: GifEditorViewModel, edit: GifEdit) {
    val index = vm.selected
    Text(
        text = stringResource(R.string.gif_frame_of, index + 1, edit.frames.size),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
    ) {
        val actions = listOf(
            R.string.delete to { vm.change { it.deleteAt(index) } },
            R.string.gif_frame_duplicate to { vm.change { it.duplicateAt(index) } },
            R.string.gif_frame_left to {
                vm.change { it.swap(index, index - 1) }
                vm.selected = (index - 1).coerceAtLeast(0)
            },
            R.string.gif_frame_right to {
                vm.change { it.swap(index, index + 1) }
                vm.selected = (index + 1).coerceAtMost(edit.frames.lastIndex)
            },
            R.string.gif_frame_reverse to { vm.change { it.reversed() } },
            R.string.gif_boomerang to { vm.change { it.boomerang() } },
            R.string.gif_drop_half to { vm.change { it.dropHalf() } }
        )
        items(actions) { (label, action) ->
            StickyButton(text = stringResource(label), onClick = action, secondary = true, compact = true)
        }
    }
}

@Composable
private fun ColumnScope.SpeedPanel(vm: GifEditorViewModel, edit: GifEdit) {
    LabeledSlider(
        label = stringResource(R.string.gif_tool_speed),
        value = edit.speed,
        range = 0.25f..4f,
        shown = "%.2f×".format(edit.speed),
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(speed = (v * 20).roundToInt() / 20f) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
        listOf(0.5f, 1f, 2f).forEach { value ->
            FilterChip(
                selected = edit.speed == value,
                onClick = { vm.change { it.copy(speed = value) } },
                label = { Text("${value.toString().removeSuffix(".0")}×") }
            )
        }
    }
    LabeledSlider(
        label = stringResource(R.string.gif_fade_in),
        value = edit.fadeInMs / 1000f,
        range = 0f..1.5f,
        shown = "%.1f s".format(edit.fadeInMs / 1000f),
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(fadeInMs = (v * 10).roundToInt() * 100) } }
    LabeledSlider(
        label = stringResource(R.string.gif_fade_out),
        value = edit.fadeOutMs / 1000f,
        range = 0f..1.5f,
        shown = "%.1f s".format(edit.fadeOutMs / 1000f),
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(fadeOutMs = (v * 10).roundToInt() * 100) } }
}

@Composable
private fun ColumnScope.QualityPanel(vm: GifEditorViewModel, edit: GifEdit) {
    Text(
        text = stringResource(R.string.gif_quality_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    Text(stringResource(R.string.gif_quality_rate), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
        listOf(1 to R.string.gif_quality_auto, 2 to R.string.gif_quality_half, 3 to R.string.gif_quality_third).forEach { (step, label) ->
            FilterChip(selected = edit.minStep == step, onClick = { vm.change { it.copy(minStep = step) } }, label = { Text(stringResource(label)) })
        }
    }
    Text(stringResource(R.string.gif_quality_size), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
        listOf(512, 448, 384).forEach { side ->
            FilterChip(selected = edit.maxSide == side, onClick = { vm.change { it.copy(maxSide = side) } }, label = { Text("$side") })
        }
    }
}

@Composable
private fun ColorRow(selected: Int, onPick: (Int) -> Unit) = LazyRow(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp)
) {
    items(Palette) { color ->
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color(color))
                .border(
                    BorderStroke(if (color == selected) 3.dp else 1.dp, if (color == selected) MaterialTheme.colorScheme.primary else Color.Gray),
                    CircleShape
                )
                .clickable { onPick(color) }
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.TextPanel(vm: GifEditorViewModel, edit: GifEdit) {
    var picking by remember { mutableStateOf(false) }
    val layers = edit.overlays
    val current = layers.getOrNull(vm.layer)
    val defaultText = stringResource(R.string.gif_text_default)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
    ) {
        item {
            StickyButton(
                text = stringResource(R.string.gif_add_text),
                onClick = {
                    vm.change { it.copy(overlays = it.overlays + Overlay(defaultText)) }
                    vm.layer = edit.overlays.size
                },
                secondary = true,
                compact = true
            )
        }
        item { StickyButton(text = stringResource(R.string.gif_add_emoji), onClick = { picking = true }, secondary = true, compact = true) }
        itemsIndexed(layers) { index, layer ->
            FilterChip(selected = index == vm.layer, onClick = { vm.layer = index }, label = { Text(layer.text.take(8), maxLines = 1) })
        }
        if (current != null) item {
            StickyButton(
                text = stringResource(R.string.delete),
                onClick = {
                    val at = vm.layer
                    vm.change { it.copy(overlays = it.overlays.filterIndexed { i, _ -> i != at }) }
                    vm.layer = (at - 1).coerceAtLeast(if (layers.size > 1) 0 else -1)
                },
                secondary = true,
                compact = true
            )
        }
    }
    if (current != null) {
        if (!current.emoji) StickyTextField(
            label = "",
            value = current.text,
            onValueChange = { text -> vm.change(live = true) { it.updateLayer(vm.layer) { l -> l.copy(text = text) } } },
            placeholder = stringResource(R.string.gif_text_placeholder),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        LabeledSlider(
            label = stringResource(R.string.text_size),
            value = current.size,
            range = 8f..192f,
            shown = current.size.roundToInt().toString(),
            vm = vm
        ) { v -> vm.change(live = true) { it.updateLayer(vm.layer) { l -> l.copy(size = v) } } }
        if (!current.emoji) ColorRow(current.color) { c -> vm.change { it.updateLayer(vm.layer) { l -> l.copy(color = c) } } }
    }
    if (picking) StickySheet(onDismissRequest = { picking = false }) {
        com.aybrkaknc.sticky.ui.components.StickerEmojiPicker(onPicked = { picked ->
            picking = false
            vm.change { it.copy(overlays = it.overlays + Overlay(picked, emoji = true, size = EMOJI_SIZE, y = 0f)) }
            vm.layer = edit.overlays.size
        })
    }
}

private const val EMOJI_SIZE = 96f

private fun GifEdit.updateLayer(index: Int, block: (Overlay) -> Overlay): GifEdit {
    if (index !in overlays.indices) return this
    return copy(overlays = overlays.mapIndexed { i, layer -> if (i == index) block(layer) else layer })
}

@Composable
private fun FilterPanel(vm: GifEditorViewModel, edit: GifEdit) {
    val decoration = edit.decoration
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
    ) {
        items(com.aybrkaknc.sticky.stickers.StickerFilter.entries) { filter ->
            FilterChip(
                selected = decoration.filter == filter,
                onClick = {
                    vm.change {
                        if (it.decoration.filter == filter) it else it.copy(decoration = it.decoration.copy(filter = filter, filterStrength = 100))
                    }
                },
                label = { Text(stringResource(filterName(filter))) }
            )
        }
    }
    LabeledSlider(
        label = stringResource(R.string.filter_strength),
        value = decoration.filterStrength.toFloat(),
        range = 0f..100f,
        shown = "${decoration.filterStrength}%",
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(filterStrength = v.roundToInt())) } }
}

private class AdjustItem(
    val label: Int,
    val range: ClosedFloatingPointRange<Float>,
    val read: (Decoration) -> Int,
    val write: (Decoration, Int) -> Decoration
)

private val AdjustItems = listOf(
    AdjustItem(R.string.adjust_exposure, -100f..100f, { it.exposure }, { d, v -> d.copy(exposure = v) }),
    AdjustItem(R.string.adjust_brightness, -100f..100f, { it.brightness }, { d, v -> d.copy(brightness = v) }),
    AdjustItem(R.string.adjust_contrast, -100f..100f, { it.contrast }, { d, v -> d.copy(contrast = v) }),
    AdjustItem(R.string.adjust_saturation, -100f..100f, { it.saturation }, { d, v -> d.copy(saturation = v) }),
    AdjustItem(R.string.adjust_warmth, -100f..100f, { it.warmth }, { d, v -> d.copy(warmth = v) }),
    AdjustItem(R.string.adjust_fade, 0f..100f, { it.fade }, { d, v -> d.copy(fade = v) }),
    AdjustItem(R.string.adjust_sharpness, 0f..100f, { it.sharpness }, { d, v -> d.copy(sharpness = v) }),
    AdjustItem(R.string.adjust_vignette, 0f..100f, { it.vignette }, { d, v -> d.copy(vignette = v) })
)

@Composable
private fun AdjustPanel(vm: GifEditorViewModel, edit: GifEdit) {
    var picked by remember { mutableIntStateOf(0) }
    val item = AdjustItems[picked]
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
    ) {
        items(AdjustItems.indices.toList()) { i ->
            FilterChip(
                selected = i == picked,
                onClick = { picked = i },
                label = { Text(stringResource(AdjustItems[i].label)) }
            )
        }
    }
    val value = item.read(edit.decoration)
    LabeledSlider(
        label = stringResource(item.label),
        value = value.toFloat(),
        range = item.range,
        shown = if (item.range.start < 0f && value > 0) "+$value" else value.toString(),
        vm = vm
    ) { v -> vm.change(live = true) { it.copy(decoration = item.write(it.decoration, (v / 5).roundToInt() * 5)) } }
}
