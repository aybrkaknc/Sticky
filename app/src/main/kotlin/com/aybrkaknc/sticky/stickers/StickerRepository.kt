package com.aybrkaknc.sticky.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.models.Sticker
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS_FOLDER
import com.aybrkaknc.sticky.util.randomString
import com.aybrkaknc.sticky.util.resolveStickerImage
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.time.Duration.Companion.minutes

private const val TRAY_SIZE = 96

/** Centers the bitmap on a transparent square so a non-square icon is never cropped. */
private fun Bitmap.centerOnSquare(size: Int): Bitmap {
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(this, (size - width) / 2f, (size - height) / 2f, null)
    return out
}

private suspend fun RequestBuilder<Bitmap>.await(onCleared: () -> Unit): Bitmap? =
    withTimeout(1.minutes) {
        suspendCoroutine { continuation ->
            into(object : CustomTarget<Bitmap>() {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) =
                    continuation.resume(resource)

                override fun onLoadCleared(placeholder: Drawable?) = onCleared()
            })
        }
    }

context(context: Context)
suspend fun Bitmap.processAndWrite(
    file: File,
    maxBytes: Long = STICKER_MAX_BYTES,
    square: Int = 0,
    processing: RequestBuilder<Bitmap>.() -> RequestBuilder<Bitmap>
) = withContext(Dispatchers.IO) {
    if (file.parentFile?.mkdirs() == true && file.exists()) return@withContext null

    var trayImageProcessed: Bitmap? = null
    trayImageProcessed = Glide
        .with(context.applicationContext)
        .asBitmap()
        .load(this@processAndWrite)
        .processing()
        .await {
            // shouldn't happen, but at least we throw instead of crash when the processed image gets cleared
            trayImageProcessed?.recycle()
            trayImageProcessed = null
        } ?: return@withContext null

    trayImageProcessed?.let { processed ->
        val out = if (square > 0) processed.centerOnSquare(square) else processed
        file.writeBytes(out.encodeWebp(maxBytes).bytes)
    }
}

object StickerRepository {
    val packs get() = stickerPacks

    context(context: Context)
    suspend fun insertPack(
        name: String,
        publisher: String,
        trayImage: Bitmap,
        animated: Boolean = false
    ): StickerPack? = withContext(Dispatchers.IO) {
        val fileName = "${randomString()}.webp"

        val pack = runCatching {
            trayImage.processAndWrite(context.resolveStickerImage(fileName), TRAY_MAX_BYTES, square = TRAY_SIZE) {
                override(TRAY_SIZE).fitCenter()
            }

            StickerPack(
                name = name,
                publisher = publisher,
                trayImageFile = fileName,
                animatedStickerPack = animated
            )
        }.getOrNull()

        pack?.copy(id = Database.insert(pack))
    }

    context(context: Context)
    suspend fun updatePack(id: Long, name: String, publisher: String, trayImage: Bitmap) = withContext(Dispatchers.IO) {
        runCatching {
            Database.transaction {
                val pack = packBlocking(id).pack
                val fileName = "${randomString()}.webp"

                launch { context.resolveStickerImage(pack.trayImageFile).delete() }

                trayImage.processAndWrite(context.resolveStickerImage(fileName), TRAY_MAX_BYTES, square = TRAY_SIZE) {
                    override(TRAY_SIZE).fitCenter()
                }
                update(
                    pack.copy(
                        name = name,
                        publisher = publisher,
                        trayImageFile = fileName
                    )
                )
                incrementPack(id)
            }
        }
    }

    context(context: Context)
    suspend fun insertSticker(
        pack: StickerPack,
        image: Bitmap,
        emojis: List<String>
    ): Sticker? = withContext(Dispatchers.IO) {
        require(emojis.size in (1..3)) { "You need 1 to 3 (inclusive) emojis for the sticker" }

        val fileName = "${randomString()}.webp"
        val imageFile = context.filesDir.resolve(STICKERS_FOLDER).resolve(fileName)

        runCatching {
            image.processAndWrite(imageFile) {
                override(512).centerCrop()
            }

            val sticker = Sticker(
                packId = pack.id,
                imageFileName = fileName,
                emojis = emojis,
                size = imageFile.length()
            )

            Database.transaction {
                incrementPack(pack.id)
            }

            sticker.copy(id = Database.insert(sticker))
        }.getOrNull()
    }

    /** Stores an already encoded animated WebP as a sticker of [pack] without re-compressing it. */
    context(context: Context)
    suspend fun insertAnimatedSticker(pack: StickerPack, bytes: ByteArray, emojis: List<String>): Sticker? =
        withContext(Dispatchers.IO) {
            require(emojis.size in (1..3)) { "You need 1 to 3 (inclusive) emojis for the sticker" }

            val fileName = "${randomString()}.webp"
            val imageFile = context.resolveStickerImage(fileName)

            runCatching {
                imageFile.parentFile?.mkdirs()
                imageFile.writeBytes(bytes)
                val sticker = Sticker(packId = pack.id, imageFileName = fileName, emojis = emojis, size = imageFile.length())
                Database.transaction { incrementPack(pack.id) }
                sticker.copy(id = Database.insert(sticker))
            }.getOrNull()
        }

    /** Restores a pack from already encoded WebP bytes, without re-compressing them. */
    context(context: Context)
    suspend fun restorePack(
        pack: StickerPack,
        trayBytes: ByteArray,
        stickers: List<Pair<List<String>, ByteArray>>
    ): StickerPack? = withContext(Dispatchers.IO) {
        runCatching {
            val trayName = "${randomString()}.webp"
            context.resolveStickerImage(trayName).apply { parentFile?.mkdirs() }.writeBytes(trayBytes)
            val packId = Database.insert(pack.copy(id = 0, trayImageFile = trayName))

            stickers.forEach { (emojis, bytes) ->
                val name = "${randomString()}.webp"
                val file = context.resolveStickerImage(name)
                file.writeBytes(bytes)
                Database.insert(Sticker(packId = packId, imageFileName = name, emojis = emojis, size = file.length()))
            }
            pack.copy(id = packId, trayImageFile = trayName)
        }.getOrNull()
    }

    context(context: Context)
    fun deleteSticker(sticker: Sticker) = Database.transaction {
        incrementPackBySticker(sticker.id)
        delete(sticker)
        context.resolveStickerImage(sticker.imageFileName).delete()
    }

    context(context: Context)
    fun deletePack(stickerPack: StickerPackWithStickers) = Database.transaction {
        delete(stickerPack.pack)
        stickerPack.stickers.forEach { deleteSticker(it) }
        context.resolveStickerImage(stickerPack.pack.trayImageFile).delete()
    }
}
