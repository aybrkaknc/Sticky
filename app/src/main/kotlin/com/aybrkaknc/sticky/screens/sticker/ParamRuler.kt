package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private val RULER_HEIGHT = 44.dp
private val RULER_PADDING = 8.dp
private val PARAM_SWIPE = 28.dp
private const val MAX_TICKS = 60

/**
 * One value at a time on a ruler, like the fine-tune page of a photo editor: the name of the value on the left,
 * a marker with the number above the ruler, and a swipe up or down to move on to the next value.
 */
@Composable
internal fun ParamRuler(vm: StickerEditorViewModel) {
    val param = vm.params.getOrNull(vm.paramIndex) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        ParamHeader(vm)
        when (param.kind) {
            ParamKind.NUMBER -> Ruler(vm, param, param.read(vm), vm.params.size)
            ParamKind.CHOICE -> ChoiceTiles(vm, param)
            ParamKind.COLOR -> Unit
        }
    }
}

/** The tune icon, the name of the current value and a swipe hint; tapping it opens the list of values. */
@Composable
internal fun ParamHeader(vm: StickerEditorViewModel) {
    val params = vm.params
    val param = params.getOrNull(vm.paramIndex) ?: return
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    run {
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { menuOpen = true }.padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(R.string.params), modifier = Modifier.size(22.dp))
                Text(text = stringResource(param.label), style = MaterialTheme.typography.labelLarge)
                if (params.size > 1) {
                    Icon(
                        painterResource(R.drawable.ic_swipe_vertical),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            StickyDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                params.forEachIndexed { index, item ->
                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(text = stringResource(item.label), modifier = Modifier.widthIn(min = 120.dp))
                                Text(text = item.format(context, item.read(vm)), color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            menuOpen = false
                            vm.selectParam(index)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Ruler(vm: StickerEditorViewModel, shown: ToolParam, value: Float, count: Int) {
    val context = LocalContext.current
    // The list of values is rebuilt on every change, so gestures read the latest one instead of restarting with it.
    val latest by rememberUpdatedState(shown)
    val param = shown
    val label = param.format(context, value)
    val tick = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val accent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val swipe = with(androidx.compose.ui.platform.LocalDensity.current) { PARAM_SWIPE.toPx() }
    val padding = with(androidx.compose.ui.platform.LocalDensity.current) { RULER_PADDING.toPx() }

    fun set(x: Float, width: Float) {
        val param = latest
        val usable = (width - 2 * padding).coerceAtLeast(1f)
        val fraction = ((x - padding) / usable).coerceIn(0f, 1f)
        val raw = param.range.start + fraction * (param.range.endInclusive - param.range.start)
        val snapped = ((raw / param.step).roundToInt() * param.step).coerceIn(param.range)
        if (snapped != param.read(vm)) param.write(vm, snapped)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(RULER_HEIGHT + 22.dp)
            .pointerInput(vm.paramIndex) {
                detectHorizontalDragGestures(
                    onDragStart = { set(it.x, size.width.toFloat()) },
                    onDragEnd = vm::commit,
                    onDragCancel = vm::commit
                ) { change, _ ->
                    change.consume()
                    set(change.position.x, size.width.toFloat())
                }
            }
            .pointerInput(vm.paramIndex) {
                detectTapGestures(
                    onTap = {
                        set(it.x, size.width.toFloat())
                        vm.commit()
                    },
                    onDoubleTap = {
                        latest.resetTo?.let { neutral ->
                            latest.write(vm, neutral)
                            vm.commit()
                        }
                    }
                )
            }
            .pointerInput(count) {
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        travelled = 0f
                        vm.paramMenu = true
                    },
                    onDragEnd = { vm.paramMenu = false },
                    onDragCancel = { vm.paramMenu = false }
                ) { change, dy ->
                    change.consume()
                    travelled += dy
                    if (abs(travelled) > swipe) {
                        // Swiping up moves to the next value, down to the one before.
                        vm.selectParam(vm.paramIndex + if (travelled < 0) 1 else -1)
                        travelled = 0f
                    }
                }
            }
    ) {
        val stepCount = ((param.range.endInclusive - param.range.start) / param.step).roundToInt().coerceAtLeast(1)
        // A fine step would draw ticks too close together, so the ruler shows every few steps.
        val tickEvery = ceil(stepCount / MAX_TICKS.toFloat()).toInt().coerceAtLeast(1)
        val steps = (stepCount / tickEvery).coerceAtLeast(1)
        val usable = size.width - 2 * padding
        val fraction = (value - param.range.start) / (param.range.endInclusive - param.range.start)
        val markerX = padding + fraction * usable
        val top = 22.dp.toPx()
        val tall = RULER_HEIGHT.toPx()
        for (index in 0..steps) {
            val x = padding + usable * index / steps
            val current = abs(x - markerX) < usable / steps / 2f
            val major = index % 4 == 0 || index == steps
            val length = when {
                current -> tall
                major -> tall * 0.7f
                else -> tall * 0.5f
            }
            drawLine(
                color = if (current) accent else tick,
                start = Offset(x, top + (tall - length) / 2f),
                end = Offset(x, top + (tall + length) / 2f),
                strokeWidth = if (current) 3.dp.toPx() else 1.5.dp.toPx()
            )
        }
        val marker = 6.dp.toPx()
        drawPath(
            Path().apply {
                moveTo(markerX - marker, top - 8.dp.toPx())
                lineTo(markerX + marker, top - 8.dp.toPx())
                lineTo(markerX, top - 1.dp.toPx())
                close()
            },
            color = accent
        )
        drawIntoCanvas {
            it.nativeCanvas.drawText(
                label,
                markerX.coerceIn(padding + 24.dp.toPx(), size.width - padding - 24.dp.toPx()),
                top - 12.dp.toPx(),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 13.dp.toPx()
                    textAlign = Paint.Align.CENTER
                }
            )
        }
    }
}

/** Big tiles for a value with a few options; the outline position gets a small drawing of each option. */
@Composable
private fun ChoiceTiles(vm: StickerEditorViewModel, param: ToolParam) {
    val context = LocalContext.current
    val current = param.read(vm).roundToInt()
    val accent = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        for (option in param.range.start.roundToInt()..param.range.endInclusive.roundToInt()) {
            val selected = option == current
            val color = if (selected) accent else idle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .border(if (selected) 2.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable {
                        param.write(vm, option.toFloat())
                        vm.commit()
                    }
                    .padding(vertical = 10.dp)
            ) {
                if (param.label == R.string.outline_position) {
                    Canvas(modifier = Modifier.size(34.dp)) {
                        val stroke = 3.dp.toPx()
                        val body = size.width * 0.5f
                        val origin = (size.width - body) / 2f
                        val corner = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                        if (option == 1) {
                            // Inside: the ring sits within the shape's own edge.
                            drawRoundRect(color.copy(alpha = 0.35f), Offset(origin - 4.dp.toPx(), origin - 4.dp.toPx()), androidx.compose.ui.geometry.Size(body + 8.dp.toPx(), body + 8.dp.toPx()), corner)
                            drawRoundRect(color, Offset(origin - 4.dp.toPx(), origin - 4.dp.toPx()), androidx.compose.ui.geometry.Size(body + 8.dp.toPx(), body + 8.dp.toPx()), corner, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        } else {
                            // Outside: the ring grows around the shape.
                            drawRoundRect(color.copy(alpha = 0.35f), Offset(origin, origin), androidx.compose.ui.geometry.Size(body, body), corner)
                            drawRoundRect(color, Offset(origin - stroke, origin - stroke), androidx.compose.ui.geometry.Size(body + 2 * stroke, body + 2 * stroke), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                        }
                    }
                }
                Text(text = param.format(context, option.toFloat()), style = MaterialTheme.typography.labelLarge, color = color)
            }
        }
    }
}
