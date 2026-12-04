package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import com.aybrkaknc.sticky.stickers.toSticker

enum class Source { IMAGE, TEXT }

/** Tools in the order the sticker is processed: the tool strip and the render pipeline share it. */
enum class Tool(@StringRes val label: Int, @DrawableRes val icon: Int) {
    CROP(R.string.step_crop, R.drawable.ic_crop),
    BACKGROUND(R.string.step_background, R.drawable.ic_background),
    TEXT(R.string.text, R.drawable.text),
    OUTLINE(R.string.tool_outline, R.drawable.ic_outline),
    SHADOW(R.string.tool_shadow, R.drawable.ic_shadow),
    FILTER(R.string.tool_filter, R.drawable.ic_vintage),
    ADJUST(R.string.tool_adjust, R.drawable.ic_tune)
}

enum class MainTab { LOOKS, TOOLS }

/** What the background tool is doing: nothing yet, picking with taps, or fixing the edges with the brush. */
enum class BgMode { NONE, SMART, BRUSH }

/** The model the background tool is waiting for the user to download. */
enum class BgNeed { AUTO, SMART }

/** One-tap combination of outline, shadow and filter, like the Looks of a photo editor. */
class Look(@StringRes val label: Int, val decoration: Decoration)

val Looks = listOf(
    Look(R.string.look_classic, Decoration(outlineWidth = 8f, shadowBlur = 4, shadowOffsetY = 2, shadowOpacity = 40)),
    Look(
        R.string.look_neon,
        Decoration(
            filter = StickerFilter.VIVID, outlineWidth = 5f, outlineColor = 0xFF7A6CF0.toInt(),
            shadowBlur = 10, shadowOffsetY = 5, shadowOpacity = 60
        )
    ),
    Look(R.string.look_mono, Decoration(filter = StickerFilter.MONO, outlineWidth = 4f, outlineColor = Color.BLACK)),
    Look(R.string.look_faded, Decoration(filter = StickerFilter.FADED, shadowBlur = 3, shadowOffsetY = 2, shadowOpacity = 30)),
    Look(R.string.look_plain, Decoration())
)

/**
 * The crop frame is a unit square; the crop rectangle ([CropState.left] to [CropState.bottom]) is cut out of it. [multiplier] 1 means the whole image fits inside it, and
 * ([offsetX], [offsetY]) moves the image centre away from the frame centre, in frame units.
 */
data class CropState(
    val multiplier: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotation: Int = 0,
    val mirror: Boolean = false,
    /** The crop rectangle inside the frame, as fractions of it. The whole frame by default. */
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    /** Width divided by height the rectangle is locked to, or 0 for a free rectangle. */
    val aspect: Float = 0f
)

/** Style of a sticker that is made from text only. */
data class StickerText(
    val text: String = "",
    val size: Float = 24f,
    val stroke: Float = 8f,
    val fill: Int = Color.WHITE,
    val strokeColor: Int = Color.BLACK
) {
    fun render(): Bitmap? = text.ifBlank { null }?.toSticker(
        size = size,
        stroke = stroke,
        fillColor = fill,
        strokeColor = strokeColor
    )
}

/** Everything the user can change and undo, except the picture itself and the cut-out. */
data class EditSettings(
    val crop: CropState = CropState(),
    val decoration: Decoration = Decoration(),
    val text: StickerText = StickerText(),
    val emojis: List<String> = emptyList()
)

/** A background-removed picture, remembered with the crop it was made from. */
class Cutout(val bitmap: Bitmap, val source: Bitmap, val crop: CropState)
