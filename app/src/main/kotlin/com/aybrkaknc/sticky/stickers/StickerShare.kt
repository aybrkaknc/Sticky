package com.aybrkaknc.sticky.stickers

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.aybrkaknc.sticky.util.resolveStickerImage
import java.io.File

/** Sends one sticker image through the system share sheet. The file is copied to the cache so it can be shared safely. */
fun Context.shareSticker(imageFileName: String) {
    val target = File(cacheDir, "shared/$imageFileName").apply {
        parentFile?.mkdirs()
        resolveStickerImage(imageFileName).copyTo(this, overwrite = true)
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/webp"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(send, null))
}

/** Shares freshly encoded sticker bytes that are not in a pack yet. */
fun Context.shareStickerBytes(bytes: ByteArray) {
    val target = File(cacheDir, "shared/sticker.webp").apply {
        parentFile?.mkdirs()
        writeBytes(bytes)
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/webp"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(send, null))
}
