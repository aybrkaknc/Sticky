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
import com.aybrkaknc.sticky.DatabaseAccessor
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.models.Sticker
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.stickers.animated.stillToAnimated
import com.aybrkaknc.sticky.util.AppLog
import java.util.UUID
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.util.randomString
import com.aybrkaknc.sticky.util.resolveStickerImage
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.time.Duration.Companion.minutes

private const val TRAY_SIZE = 96

/** WhatsApp takes at most this many stickers in a pack. */
const val MAX_PACK_STICKERS = 30
const val MAX_STICKER_NAME = 40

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
        trayImage: Bitmap
    ): StickerPack? = withContext(Dispatchers.IO) {
        val fileName = "${randomString()}.webp"

        val pack = runCatching {
            trayImage.processAndWrite(context.resolveStickerImage(fileName), TRAY_MAX_BYTES, square = TRAY_SIZE) {
                override(TRAY_SIZE).fitCenter()
            }

            StickerPack(
                name = name,
                publisher = publisher,
                trayImageFile = fileName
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

    /** Draws [image] as a 512 px sticker and returns its WebP bytes. */
    context(context: Context)
    private suspend fun encodeSticker(image: Bitmap): ByteArray? = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "encode/${randomString()}.webp")
        runCatching {
            image.processAndWrite(temp) { override(STICKER_SIZE).centerCrop() }
            temp.readBytes()
        }.also { temp.delete() }.getOrNull()
    }

    private fun Context.writeImage(bytes: ByteArray): String {
        val name = "${randomString()}.webp"
        resolveStickerImage(name).apply { parentFile?.mkdirs() }.writeBytes(bytes)
        return name
    }

    private fun Context.deleteIfUnused(name: String) {
        if (Database.fileUses(name) == 0) resolveStickerImage(name).delete()
    }

    private fun <T> inTransaction(block: () -> T): T {
        var result: T? = null
        DatabaseAccessor.instance.runInTransaction { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    /** Puts an encoded WebP into the library. */
    context(context: Context)
    suspend fun addMedia(
        bytes: ByteArray,
        emojis: List<String>,
        name: String = "",
        uuid: String = UUID.randomUUID().toString(),
        animated: Boolean? = null
    ): Media? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = context.writeImage(bytes)
            val file = context.resolveStickerImage(fileName)
            val media = Media(
                uuid = uuid,
                fileName = fileName,
                emojis = emojis,
                size = file.length(),
                animated = animated ?: isAnimatedWebp(file),
                name = name
            )
            media.copy(id = Database.insert(media))
        }.getOrNull()
    }

    context(context: Context)
    suspend fun insertSticker(image: Bitmap, emojis: List<String>, name: String = ""): Media? {
        require(emojis.size in (1..3)) { "You need 1 to 3 (inclusive) emojis for the sticker" }
        val bytes = encodeSticker(image) ?: return null
        return addMedia(bytes, emojis, name = name, animated = false)
    }

    /** Stores an already encoded animated WebP without re-compressing it. */
    context(context: Context)
    suspend fun insertAnimatedSticker(bytes: ByteArray, emojis: List<String>, name: String = ""): Media? {
        require(emojis.size in (1..3)) { "You need 1 to 3 (inclusive) emojis for the sticker" }
        return addMedia(bytes, emojis, name = name, animated = true)
    }

    context(context: Context)
    suspend fun replaceSticker(mediaId: Long, image: Bitmap, emojis: List<String>): Media? {
        val bytes = encodeSticker(image) ?: return null
        return replaceMedia(mediaId, bytes, emojis, animated = false)
    }

    /** Changes a library picture itself; every pack that holds it follows. */
    context(context: Context)
    suspend fun replaceMedia(mediaId: Long, bytes: ByteArray, emojis: List<String>, animated: Boolean): Media? =
        withContext(Dispatchers.IO) {
            runCatching {
                val old = Database.mediaBlocking(mediaId) ?: return@runCatching null
                val fileName = context.writeImage(bytes)
                val media = old.copy(
                    fileName = fileName,
                    emojis = emojis,
                    size = context.resolveStickerImage(fileName).length(),
                    animated = animated
                )
                inTransaction {
                    Database.update(media)
                    Database.entriesOfMedia(mediaId).map { it.packId }.distinct().forEach { context.rebuild(it) }
                    context.deleteIfUnused(old.fileName)
                }
                media
            }.getOrNull()
        }

    /** Adds library pictures to a pack, skipping ones it already holds and anything past the limit. */
    context(context: Context)
    suspend fun addToPack(packId: Long, mediaIds: List<Long>): Int = withContext(Dispatchers.IO) {
        runCatching {
            inTransaction {
                val held = Database.entries(packId)
                val fresh = mediaIds.distinct()
                    .filter { id -> held.none { it.mediaId == id } }
                    .take((MAX_PACK_STICKERS - held.size).coerceAtLeast(0))
                    .mapNotNull { Database.mediaBlocking(it) }
                fresh.forEach {
                    Database.insert(
                        Sticker(packId = packId, imageFileName = it.fileName, emojis = it.emojis, size = it.size, name = it.name, mediaId = it.id)
                    )
                }
                if (fresh.isNotEmpty()) context.rebuild(packId)
                fresh.size
            }
        }.onFailure { AppLog.log("pack", "add failed", it) }.getOrDefault(0)
    }

    context(context: Context)
    suspend fun removeFromPack(entries: List<Sticker>) = withContext(Dispatchers.IO) {
        inTransaction {
            entries.forEach {
                Database.delete(it)
                context.deleteIfUnused(it.imageFileName)
            }
            entries.map { it.packId }.distinct().forEach { context.rebuild(it) }
        }
    }

    /** Removes pictures from the library and from every pack that holds them. */
    context(context: Context)
    suspend fun deleteMedia(items: List<Media>) = withContext(Dispatchers.IO) {
        inTransaction {
            val packs = mutableSetOf<Long>()
            items.forEach { media ->
                val entries = Database.entriesOfMedia(media.id)
                entries.forEach {
                    packs += it.packId
                    Database.delete(it)
                    context.deleteIfUnused(it.imageFileName)
                }
                Database.delete(media)
                context.deleteIfUnused(media.fileName)
            }
            packs.forEach { context.rebuild(it) }
        }
    }

    suspend fun renameMedia(media: Media, name: String) = withContext(Dispatchers.IO) {
        inTransaction {
            Database.update(media.copy(name = name))
            Database.entriesOfMedia(media.id).forEach { Database.update(it.copy(name = name)) }
        }
    }

    /**
     * Brings a pack in line with its pictures. WhatsApp wants all stickers of a pack to be of one kind, so a pack
     * with at least one moving picture is animated and its still ones are sent as two frame animations.
     */
    private fun Context.rebuild(packId: Long) {
        val pack = Database.packOrNull(packId) ?: return
        val entries = Database.entries(packId).mapNotNull { entry ->
            Database.mediaBlocking(entry.mediaId)?.let { entry to it }
        }
        val moving = entries.map { (_, media) -> isAnimatedWebp(resolveStickerImage(media.fileName)) }
        val animated = moving.any { it }
        entries.forEachIndexed { index, (entry, media) ->
            val file = if (animated && !moving[index]) animatedCopy(media.fileName) else media.fileName
            val updated = entry.copy(
                imageFileName = file,
                emojis = media.emojis,
                name = media.name,
                size = resolveStickerImage(file).length()
            )
            if (updated != entry) {
                Database.update(updated)
                if (file != entry.imageFileName) deleteIfUnused(entry.imageFileName)
            }
        }
        Database.update(pack.copy(animatedStickerPack = animated, imageDataVersion = pack.imageDataVersion + 1))
    }

    private fun Context.animatedCopy(fileName: String): String {
        val name = fileName.removeSuffix(".webp") + "_anim.webp"
        val target = resolveStickerImage(name)
        if (!target.exists()) target.writeBytes(stillToAnimated(resolveStickerImage(fileName).readBytes()))
        return name
    }

    /** Creates a pack from a backup; its pictures are already in the library. */
    context(context: Context)
    suspend fun restorePack(pack: StickerPack, trayBytes: ByteArray, mediaIds: List<Long>): StickerPack? =
        withContext(Dispatchers.IO) {
            runCatching {
                val trayName = context.writeImage(trayBytes)
                val packId = Database.insert(pack.copy(id = 0, trayImageFile = trayName, animatedStickerPack = false))
                addToPack(packId, mediaIds)
                pack.copy(id = packId, trayImageFile = trayName)
            }.getOrNull()
        }

    /** Deletes a pack. Its pictures stay in the library. */
    context(context: Context)
    fun deletePack(stickerPack: StickerPackWithStickers) = Database.transaction {
        delete(stickerPack.pack)
        stickerPack.stickers.forEach { context.deleteIfUnused(it.imageFileName) }
        context.resolveStickerImage(stickerPack.pack.trayImageFile).delete()
    }
}
