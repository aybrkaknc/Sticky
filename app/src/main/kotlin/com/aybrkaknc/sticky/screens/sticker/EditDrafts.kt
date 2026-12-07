package com.aybrkaknc.sticky.screens.sticker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.aybrkaknc.sticky.stickers.Decoration
import com.aybrkaknc.sticky.stickers.StickerFilter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** An unfinished sticker: what it was made from and every edit setting. A cut-out is not kept. */
class Draft(val source: Source, val original: Bitmap?, val settings: EditSettings)

/** The unfinished sticker, kept in app storage so a killed app does not lose the work in progress. */
object EditDrafts {
    private const val SETTINGS = "settings.json"
    private const val ORIGINAL = "original.png"

    /** Drafts used to be kept per pack; the newest of those is taken over. */
    private fun dir(context: Context): File {
        val root = File(context.filesDir, "drafts")
        val draft = File(root, "0")
        if (!draft.exists()) root.listFiles()?.maxByOrNull { it.lastModified() }?.renameTo(draft)
        return draft
    }

    fun save(context: Context, vm: StickerEditorViewModel) {
        val source = vm.source ?: return clear(context)
        val folder = dir(context).apply { mkdirs() }
        val image = File(folder, ORIGINAL)
        val bitmap = vm.original
        if (source == Source.IMAGE && bitmap != null) {
            image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        } else image.delete()
        File(folder, SETTINGS).writeText(
            JSONObject().put("source", source.name).put("settings", vm.settings.toJson()).toString()
        )
    }

    fun exists(context: Context) = File(dir(context), SETTINGS).exists()

    fun load(context: Context): Draft? = runCatching {
        val folder = dir(context)
        val json = JSONObject(File(folder, SETTINGS).readText())
        val source = Source.valueOf(json.getString("source"))
        val image = File(folder, ORIGINAL).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        if (source == Source.IMAGE && image == null) return null
        Draft(source, image, json.getJSONObject("settings").toSettings())
    }.getOrNull()

    fun clear(context: Context) {
        dir(context).deleteRecursively()
    }

    private const val PNG_QUALITY = 100
}

private fun EditSettings.toJson() = JSONObject()
    .put("mirror", crop.mirror)
    .put("multiplier", crop.multiplier.toDouble())
    .put("offsetX", crop.offsetX.toDouble())
    .put("offsetY", crop.offsetY.toDouble())
    .put("turns", crop.turns)
    .put("angle", crop.angle.toDouble())
    .put("left", crop.left.toDouble()).put("top", crop.top.toDouble())
    .put("right", crop.right.toDouble()).put("bottom", crop.bottom.toDouble())
    .put("aspect", crop.aspect.toDouble())
    .put("emojis", JSONArray(emojis))
    .put("text", JSONObject()
        .put("text", text.text).put("size", text.size.toDouble()).put("stroke", text.stroke.toDouble())
        .put("fill", text.fill).put("strokeColor", text.strokeColor))
    .put("decoration", decoration.toJson())

private fun Decoration.toJson() = JSONObject()
    .put("filter", filter.name).put("filterStrength", filterStrength).put("outlineWidth", outlineWidth.toDouble()).put("outlineColor", outlineColor).put("outlineInside", outlineInside)
    .put("shadowBlur", shadowBlur).put("shadowOpacity", shadowOpacity)
    .put("shadowOffsetX", shadowOffsetX).put("shadowOffsetY", shadowOffsetY).put("shadowColor", shadowColor)
    .put("brightness", brightness).put("contrast", contrast).put("saturation", saturation).put("warmth", warmth).put("exposure", exposure).put("highlights", highlights).put("shadows", shadows)
    .put("tint", tint).put("fade", fade).put("sharpness", sharpness).put("vignette", vignette)
    .put("text", text).put("textSize", textSize.toDouble()).put("textStroke", textStroke.toDouble())
    .put("textFill", textFill).put("textStrokeColor", textStrokeColor).put("textX", textX.toDouble()).put("textY", textY.toDouble())

private fun JSONObject.toSettings(): EditSettings {
    val emojiArray = getJSONArray("emojis")
    val text = getJSONObject("text")
    return EditSettings(
        crop = CropState(
            multiplier = getDouble("multiplier").toFloat(),
            offsetX = getDouble("offsetX").toFloat(),
            offsetY = getDouble("offsetY").toFloat(),
            turns = if (has("turns")) getInt("turns") else Math.floorMod(Math.round(getInt("rotation") / 90f), 4),
            angle = if (has("angle")) getDouble("angle").toFloat() else getInt("rotation") - 90f * Math.round(getInt("rotation") / 90f),
            mirror = getBoolean("mirror"),
            left = optDouble("left", 0.0).toFloat(),
            top = optDouble("top", 0.0).toFloat(),
            right = optDouble("right", 1.0).toFloat(),
            bottom = optDouble("bottom", 1.0).toFloat(),
            aspect = optDouble("aspect", 0.0).toFloat()
        ),
        decoration = getJSONObject("decoration").toDecoration(),
        text = StickerText(
            text = text.getString("text"),
            size = text.getDouble("size").toFloat(),
            stroke = text.getDouble("stroke").toFloat(),
            fill = text.getInt("fill"),
            strokeColor = text.getInt("strokeColor")
        ),
        emojis = List(emojiArray.length()) { emojiArray.getString(it) }
    )
}

private fun JSONObject.toDecoration() = Decoration(
    filter = StickerFilter.valueOf(getString("filter")),
    filterStrength = optInt("filterStrength", 100),
    outlineWidth = getDouble("outlineWidth").toFloat(),
    outlineInside = optBoolean("outlineInside", false),
    outlineColor = getInt("outlineColor"),
    shadowBlur = getInt("shadowBlur"),
    shadowOpacity = getInt("shadowOpacity"),
    shadowOffsetX = getInt("shadowOffsetX"),
    shadowOffsetY = getInt("shadowOffsetY"),
    shadowColor = getInt("shadowColor"),
    brightness = getInt("brightness"),
    contrast = getInt("contrast"),
    saturation = getInt("saturation"),
    warmth = getInt("warmth"),
    exposure = optInt("exposure", 0),
    highlights = optInt("highlights", 0),
    shadows = optInt("shadows", 0),
    tint = optInt("tint", 0),
    fade = optInt("fade", 0),
    sharpness = optInt("sharpness", 0),
    vignette = optInt("vignette", 0),
    text = getString("text"),
    textSize = getDouble("textSize").toFloat(),
    textStroke = getDouble("textStroke").toFloat(),
    textFill = getInt("textFill"),
    textStrokeColor = getInt("textStrokeColor"),
    textX = getDouble("textX").toFloat(),
    textY = getDouble("textY").toFloat()
)
