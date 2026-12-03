package com.aybrkaknc.sticky.stickers.whatsapp

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.models.StickerPack

context(activity: Activity)
fun StickerPack.addToWhatsapp() = runCatching {
    val intent = Intent.createChooser(
        /* target = */ Intent().apply {
            action = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
            putExtra("sticker_pack_id", id.toString())
            putExtra("sticker_pack_authority", STICKER_APP_AUTHORITY)
            putExtra("sticker_pack_name", name)
        },
        /* title = */ activity.getString(R.string.add_to_title)
    )
    activity.startActivityForResult(intent, 200)
}.onFailure {
    Toast.makeText(
        activity,
        activity.getString(R.string.error_whatsapp_not_installed),
        Toast.LENGTH_SHORT
    ).show()
}
