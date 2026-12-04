@file:Suppress("TooManyFunctions")

package com.aybrkaknc.sticky.screens.sticker

import android.content.Context
import android.graphics.Color
import androidx.annotation.StringRes
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.hasShadow
import kotlin.math.roundToInt

val Palette = listOf(
    Color.WHITE, Color.BLACK, 0xFFFFD84D.toInt(), 0xFFFF7AA2.toInt(),
    0xFF7A6CF0.toInt(), 0xFFE5484D.toInt(), 0xFF3DD68C.toInt(), 0xFF4DA3FF.toInt()
)

private val PaletteNames = listOf(
    R.string.color_white, R.string.color_black, R.string.color_yellow, R.string.color_pink,
    R.string.color_purple, R.string.color_red, R.string.color_green, R.string.color_blue
)

private val FilterNames = mapOf(
    StickerFilter.ORIGINAL to R.string.filter_original,
    StickerFilter.VIVID to R.string.filter_vivid,
    StickerFilter.FADED to R.string.filter_faded,
    StickerFilter.MONO to R.string.filter_mono,
    StickerFilter.WARM to R.string.filter_warm,
    StickerFilter.COOL to R.string.filter_cool,
    StickerFilter.SEPIA to R.string.filter_sepia,
    StickerFilter.RETRO to R.string.filter_retro,
    StickerFilter.NOIR to R.string.filter_noir,
    StickerFilter.POP to R.string.filter_pop
)

internal fun filterName(filter: StickerFilter) = FilterNames.getValue(filter)

enum class ParamKind { NUMBER, COLOR, CHOICE }

/** A value the user can change by dragging on the canvas or by picking it from the parameter menu. */
@Suppress("LongParameterList")
class ToolParam(
    @StringRes val label: Int,
    val range: ClosedFloatingPointRange<Float>,
    val step: Float,
    val kind: ParamKind,
    val read: (StickerEditorViewModel) -> Float,
    val write: (StickerEditorViewModel, Float) -> Unit,
    val format: (Context, Float) -> String,
    /** Set for color params: the exact color, which may be a custom one outside [Palette]. */
    val readColor: ((StickerEditorViewModel) -> Int)? = null,
    val writeColor: ((StickerEditorViewModel, Int) -> Unit)? = null,
    /** Set for sliders that have a neutral value; a double tap on the label puts the slider back there. */
    val resetTo: Float? = null
)

private fun number(
    @StringRes label: Int,
    range: ClosedFloatingPointRange<Float>,
    step: Float = 1f,
    read: (StickerEditorViewModel) -> Float,
    write: (StickerEditorViewModel, Float) -> Unit,
    format: (Context, Float) -> String = { _, v -> v.roundToInt().toString() },
    resetTo: Float? = null
) = ToolParam(label, range, step, ParamKind.NUMBER, read, write, format, resetTo = resetTo)

private fun color(
    @StringRes label: Int,
    read: (EditSettings) -> Int,
    write: (EditSettings, Int) -> EditSettings
) = ToolParam(
    label = label,
    range = 0f..(Palette.size - 1).toFloat(),
    step = 1f,
    kind = ParamKind.COLOR,
    read = { Palette.indexOf(read(it.settings)).coerceAtLeast(0).toFloat() },
    write = { vm, v -> vm.change(live = true) { write(it, Palette[v.roundToInt().coerceIn(Palette.indices)]) } },
    format = { context, v -> context.getString(PaletteNames[v.roundToInt().coerceIn(Palette.indices)]) },
    readColor = { read(it.settings) },
    writeColor = { vm, value -> vm.change(live = true) { write(it, value) } }
)

private fun cropParams() = listOf(
    number(
        label = R.string.crop_angle,
        range = -45f..45f,
        step = 0.5f,
        read = { it.settings.crop.angle },
        write = { vm, v -> vm.change(live = true) { it.copy(crop = it.crop.copy(angle = v)) } },
        format = { _, v -> "%.1f°".format(v) },
        resetTo = 0f
    ),
    number(
        label = R.string.crop_zoom,
        range = 0.3f..4f,
        step = 0.05f,
        read = { it.settings.crop.multiplier },
        write = { vm, v -> vm.change(live = true) { it.copy(crop = it.crop.copy(multiplier = v)) } },
        format = { _, v -> "%.2f×".format(v) },
        resetTo = 1f
    )
)

/** The brush has its own controls under the canvas, so the background tool has no drag parameters. */
private fun backgroundParams() = emptyList<ToolParam>()

private fun textParams(source: Source?): List<ToolParam> = if (source == Source.TEXT) listOf(
    number(
        label = R.string.text_size,
        range = 2f..128f,
        read = { it.settings.text.size },
        write = { vm, v -> vm.change(live = true) { it.copy(text = it.text.copy(size = v)) } }
    ),
    number(
        label = R.string.contour_thickness,
        range = 0f..48f,
        read = { it.settings.text.stroke },
        write = { vm, v -> vm.change(live = true) { it.copy(text = it.text.copy(stroke = v)) } }
    ),
    color(R.string.text_color, { it.text.fill }, { s, c -> s.copy(text = s.text.copy(fill = c)) }),
    color(R.string.text_contour_color, { it.text.strokeColor }, { s, c -> s.copy(text = s.text.copy(strokeColor = c)) })
) else listOf(
    number(
        label = R.string.text_size,
        range = 8f..128f,
        read = { it.settings.decoration.textSize },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(textSize = v)) } }
    ),
    number(
        label = R.string.contour_thickness,
        range = 0f..48f,
        read = { it.settings.decoration.textStroke },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(textStroke = v)) } }
    ),
    number(
        label = R.string.text_position_y,
        range = -45f..45f,
        read = { it.settings.decoration.textY },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(textY = v)) } }
    ),
    number(
        label = R.string.text_position_x,
        range = -30f..30f,
        read = { it.settings.decoration.textX },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(textX = v)) } }
    ),
    color(R.string.text_color, { it.decoration.textFill }, { s, c -> s.copy(decoration = s.decoration.copy(textFill = c)) }),
    color(
        R.string.text_contour_color,
        { it.decoration.textStrokeColor },
        { s, c -> s.copy(decoration = s.decoration.copy(textStrokeColor = c)) }
    )
)

private fun outlineParams() = listOf(
    number(
        label = R.string.outline_width,
        range = 0f..24f,
        step = 0.5f,
        read = { it.settings.decoration.outlineWidth },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineWidth = v)) } },
        format = { context, v ->
            when {
                v < 0.25f -> context.getString(R.string.off)
                v % 1f == 0f -> v.roundToInt().toString()
                else -> "%.1f".format(v)
            }
        }
    ),
    ToolParam(
        label = R.string.outline_position,
        range = 0f..1f,
        step = 1f,
        kind = ParamKind.CHOICE,
        read = { if (it.settings.decoration.outlineInside) 1f else 0f },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(outlineInside = v >= 0.5f)) } },
        format = { context, v -> context.getString(if (v >= 0.5f) R.string.outline_inside else R.string.outline_outside) }
    ),
    color(
        R.string.outline_color,
        { it.decoration.outlineColor },
        { s, c -> s.copy(decoration = s.decoration.copy(outlineColor = c)) }
    )
)

private fun shadowParams() = listOf(
    number(
        label = R.string.shadow_blur,
        range = 0f..30f,
        read = { it.settings.decoration.shadowBlur.toFloat() },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(shadowBlur = v.roundToInt())) } }
    ),
    number(
        label = R.string.shadow_opacity,
        range = 0f..100f,
        step = 5f,
        read = { it.settings.decoration.shadowOpacity.toFloat() },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(shadowOpacity = v.roundToInt())) } },
        format = { _, v -> "${v.roundToInt()}%" }
    ),
    number(
        label = R.string.shadow_offset_x,
        range = -24f..24f,
        read = { it.settings.decoration.shadowOffsetX.toFloat() },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(shadowOffsetX = v.roundToInt())) } }
    ),
    number(
        label = R.string.shadow_offset_y,
        range = -24f..24f,
        read = { it.settings.decoration.shadowOffsetY.toFloat() },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(shadowOffsetY = v.roundToInt())) } }
    ),
    color(
        R.string.shadow_color,
        { it.decoration.shadowColor },
        { s, c -> s.copy(decoration = s.decoration.copy(shadowColor = c)) }
    )
)

/** One Adjust slider: a whole number kept in [Decoration]; sliders that go below zero show a sign and reset to zero. */
private fun adjust(
    @StringRes label: Int,
    range: ClosedFloatingPointRange<Float> = -100f..100f,
    read: (Decoration) -> Int,
    write: (Decoration, Int) -> Decoration
) = number(
    label = label,
    range = range,
    step = 5f,
    read = { read(it.settings.decoration).toFloat() },
    write = { vm, v -> vm.change(live = true) { it.copy(decoration = write(it.decoration, v.roundToInt())) } },
    format = { _, v -> if (range.start < 0f && v.roundToInt() > 0) "+${v.roundToInt()}" else v.roundToInt().toString() },
    resetTo = 0f
)

private fun adjustParams() = listOf(
    adjust(R.string.adjust_exposure, read = { it.exposure }, write = { d, v -> d.copy(exposure = v) }),
    adjust(R.string.adjust_brightness, read = { it.brightness }, write = { d, v -> d.copy(brightness = v) }),
    adjust(R.string.adjust_contrast, read = { it.contrast }, write = { d, v -> d.copy(contrast = v) }),
    adjust(R.string.adjust_highlights, read = { it.highlights }, write = { d, v -> d.copy(highlights = v) }),
    adjust(R.string.adjust_shadows, read = { it.shadows }, write = { d, v -> d.copy(shadows = v) }),
    adjust(R.string.adjust_saturation, read = { it.saturation }, write = { d, v -> d.copy(saturation = v) }),
    adjust(R.string.adjust_warmth, read = { it.warmth }, write = { d, v -> d.copy(warmth = v) }),
    adjust(R.string.adjust_tint, read = { it.tint }, write = { d, v -> d.copy(tint = v) }),
    adjust(R.string.adjust_fade, range = 0f..100f, read = { it.fade }, write = { d, v -> d.copy(fade = v) }),
    adjust(R.string.adjust_sharpness, range = 0f..100f, read = { it.sharpness }, write = { d, v -> d.copy(sharpness = v) }),
    adjust(R.string.adjust_vignette, range = 0f..100f, read = { it.vignette }, write = { d, v -> d.copy(vignette = v) })
)

private fun filterParams() = listOf(
    ToolParam(
        label = R.string.filter_type,
        range = 0f..(StickerFilter.entries.size - 1).toFloat(),
        step = 1f,
        kind = ParamKind.CHOICE,
        read = { it.settings.decoration.filter.ordinal.toFloat() },
        write = { vm, v ->
            val picked = StickerFilter.entries[v.roundToInt()]
            // A different look starts at full strength; picking the same one again keeps the strength.
            vm.change(live = true) {
                if (it.decoration.filter == picked) it else it.copy(decoration = it.decoration.copy(filter = picked, filterStrength = 100))
            }
        },
        format = { context, v -> context.getString(FilterNames.getValue(StickerFilter.entries[v.roundToInt()])) }
    ),
    number(
        label = R.string.filter_strength,
        range = 0f..100f,
        step = 5f,
        read = { it.settings.decoration.filterStrength.toFloat() },
        write = { vm, v -> vm.change(live = true) { it.copy(decoration = it.decoration.copy(filterStrength = v.roundToInt())) } },
        format = { _, v -> "${v.roundToInt()}%" }
    )
)

fun paramsFor(tool: Tool, source: Source?): List<ToolParam> = when (tool) {
    Tool.CROP -> cropParams()
    Tool.BACKGROUND -> backgroundParams()
    Tool.TEXT -> textParams(source)
    Tool.OUTLINE -> outlineParams()
    Tool.SHADOW -> shadowParams()
    Tool.FILTER -> filterParams()
    Tool.ADJUST -> adjustParams()
}

/** Whether [tool] currently changes the sticker. Drives the dots in the tool strip and the edits list. */
fun StickerEditorViewModel.isApplied(tool: Tool) = when (tool) {
    Tool.CROP -> settings.crop != CropState()
    Tool.BACKGROUND -> validCutout != null
    Tool.TEXT -> if (source == Source.TEXT) settings.text.text.isNotBlank() else settings.decoration.text.isNotBlank()
    Tool.OUTLINE -> settings.decoration.outlineWidth > 0f
    Tool.SHADOW -> settings.decoration.hasShadow
    Tool.FILTER -> settings.decoration.filter != StickerFilter.ORIGINAL
    Tool.ADJUST -> settings.decoration.adjusted
}

fun StickerEditorViewModel.summary(context: Context, tool: Tool): String {
    if (tool == Tool.BACKGROUND) return context.getString(R.string.bg_removed)
    val values = paramsFor(tool, source).joinToString(" · ") {
        "${context.getString(it.label)} ${it.format(context, it.read(this))}"
    }
    val text = if (tool == Tool.TEXT) {
        val value = if (source == Source.TEXT) settings.text.text else settings.decoration.text
        "\"$value\" · "
    } else ""
    return text + values
}
