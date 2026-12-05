package com.aybrkaknc.sticky.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.aybrkaknc.sticky.R

enum class PresetCategory { ANIMALS, FACES, OBJECTS, SYMBOLS }

/** Built-in pack icons. They are rendered to a tray bitmap when a pack is saved, so no icon file is needed. */
enum class PresetIcon(@DrawableRes val res: Int, val category: PresetCategory) {
    CAT(R.drawable.preset_cat, PresetCategory.ANIMALS),
    DOG(R.drawable.preset_dog, PresetCategory.ANIMALS),
    FISH(R.drawable.preset_fish, PresetCategory.ANIMALS),
    BIRD(R.drawable.preset_bird, PresetCategory.ANIMALS),
    RABBIT(R.drawable.preset_rabbit, PresetCategory.ANIMALS),
    BEAR(R.drawable.preset_bear, PresetCategory.ANIMALS),
    FOX(R.drawable.preset_fox, PresetCategory.ANIMALS),
    OWL(R.drawable.preset_owl, PresetCategory.ANIMALS),
    FROG(R.drawable.preset_frog, PresetCategory.ANIMALS),
    SMILE(R.drawable.preset_smile, PresetCategory.FACES),
    LAUGH(R.drawable.preset_laugh, PresetCategory.FACES),
    WINK(R.drawable.preset_wink, PresetCategory.FACES),
    COOL(R.drawable.preset_cool, PresetCategory.FACES),
    LOVE(R.drawable.preset_love, PresetCategory.FACES),
    CRY(R.drawable.preset_cry, PresetCategory.FACES),
    ANGRY(R.drawable.preset_angry, PresetCategory.FACES),
    SLEEP(R.drawable.preset_sleep, PresetCategory.FACES),
    WOW(R.drawable.preset_wow, PresetCategory.FACES),
    CAKE(R.drawable.preset_cake, PresetCategory.OBJECTS),
    COFFEE(R.drawable.preset_coffee, PresetCategory.OBJECTS),
    CAMERA(R.drawable.preset_camera, PresetCategory.OBJECTS),
    MUSIC(R.drawable.preset_music, PresetCategory.OBJECTS),
    GAME(R.drawable.preset_game, PresetCategory.OBJECTS),
    BOOK(R.drawable.preset_book, PresetCategory.OBJECTS),
    ROCKET(R.drawable.preset_rocket, PresetCategory.OBJECTS),
    GIFT(R.drawable.preset_gift, PresetCategory.OBJECTS),
    CROWN(R.drawable.preset_crown, PresetCategory.OBJECTS),
    HEART(R.drawable.preset_heart, PresetCategory.SYMBOLS),
    STAR(R.drawable.preset_star, PresetCategory.SYMBOLS),
    BOLT(R.drawable.preset_bolt, PresetCategory.SYMBOLS),
    FIRE(R.drawable.preset_fire, PresetCategory.SYMBOLS),
    MOON(R.drawable.preset_moon, PresetCategory.SYMBOLS),
    SUN(R.drawable.preset_sun, PresetCategory.SYMBOLS),
    CLOUD(R.drawable.preset_cloud, PresetCategory.SYMBOLS),
    FLOWER(R.drawable.preset_flower, PresetCategory.SYMBOLS),
    LEAF(R.drawable.preset_leaf, PresetCategory.SYMBOLS);

    companion object {
        const val BG_COLOR = 0xFFFFB872.toInt()
        const val INK_COLOR = 0xFF4A2800.toInt()
    }
}

/** Draws the icon on an amber rounded square, ready to be saved as a WhatsApp tray image. */
fun PresetIcon.render(context: Context, size: Int = 192): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), size / 4f, size / 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PresetIcon.BG_COLOR })
    val drawable = ContextCompat.getDrawable(context, res)?.mutate() ?: return bitmap
    val inset = (size * 0.22f).toInt()
    drawable.setBounds(inset, inset, size - inset, size - inset)
    DrawableCompat.setTint(drawable, PresetIcon.INK_COLOR)
    drawable.draw(canvas)
    return bitmap
}
