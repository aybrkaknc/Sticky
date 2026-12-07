package com.aybrkaknc.sticky.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.backup.Backup
import com.aybrkaknc.sticky.backup.BackupSnapshot
import com.aybrkaknc.sticky.backup.Manifest
import com.aybrkaknc.sticky.backup.Pack
import com.aybrkaknc.sticky.backup.Sticker
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.useAsInput
import com.aybrkaknc.sticky.util.useAsOutput
import java.util.UUID
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

object BackupRepository {
    private val backupScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val mutex = Mutex()

    const val MIME_TYPE = "application/zip"

    class BackupScope internal constructor()

    @OptIn(ExperimentalContracts::class)
    fun <T> obtain(block: suspend BackupScope.() -> T): Job {
        contract {
            callsInPlace(block, InvocationKind.EXACTLY_ONCE)
        }

        return backupScope.launch {
            try {
                mutex.withLock {
                    BackupScope().block()
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e

                Log.e("BackupRepository", "A backup error was caught:")
                e.printStackTrace()
            }
        }
    }

    /** Section that holds library pictures which are in no pack. It never becomes a pack on restore. */
    const val LIBRARY_UUID = "00000000-0000-0000-0000-000000000001"
    private const val LIBRARY_NAME = "Sticky library"

    /** Library pictures that no pack holds. */
    fun looseMedia(packs: List<StickerPackWithStickers>, library: List<Media>): List<Media> {
        val held = packs.flatMap { pack -> pack.stickers.map { it.mediaId } }.toSet()
        return library.filter { it.id !in held }
    }

    context(context: Context)
    fun buildBackup(packs: List<StickerPackWithStickers>, author: String, loose: List<Media> = emptyList()): ByteArray {
        val library = Database.libraryBlocking().associateBy { it.id }
        val packMeta = packs.associate {
            packMeta(it.pack) to context.resolveStickerImage(it.pack.trayImageFile)
        }.toMutableMap()
        // The original picture is saved, not the animated copy a mixed pack sends to WhatsApp.
        val stickers = packs.flatMap { pack ->
            pack.stickers.map { entry ->
                val media = library[entry.mediaId]
                val file = media?.fileName ?: entry.imageFileName
                stickerMeta(UUID.fromString(pack.pack.uuid), file, media, entry.emojis) to context.resolveStickerImage(file)
            }
        }.toMap().toMutableMap()

        if (loose.isNotEmpty()) {
            val section = UUID.fromString(LIBRARY_UUID)
            val cover = loose.first().fileName
            val pack = StickerPack(name = LIBRARY_NAME, publisher = author, trayImageFile = cover, uuid = LIBRARY_UUID)
            packMeta[packMeta(pack)] = context.resolveStickerImage(cover)
            loose.forEach {
                stickers[stickerMeta(section, it.fileName, it, it.emojis)] = context.resolveStickerImage(it.fileName)
            }
        }

        return Backup.backup(
            meta = Manifest.Meta(author = author, date = System.currentTimeMillis()),
            packs = packMeta,
            stickers = stickers
        )
    }

    private fun packMeta(pack: StickerPack) = Pack.Meta(
        id = UUID.fromString(pack.uuid),
        name = pack.name,
        author = pack.publisher,
        iconFile = pack.trayImageFile,
        email = pack.publisherEmail,
        website = pack.publisherWebsite,
        privacyPolicy = pack.privacyPolicyWebsite,
        licenseAgreement = pack.licenseAgreementWebsite,
        version = pack.imageDataVersion,
        avoidCache = pack.avoidCache,
        animated = pack.animatedStickerPack,
        appStoreLink = pack.iosAppStoreLink,
        playStoreLink = pack.androidPlayStoreLink
    )

    private fun stickerMeta(packId: UUID, file: String, media: Media?, emojis: List<String>) = Sticker.Meta(
        id = media?.let { UUID.fromString(it.uuid) } ?: UUID.randomUUID(),
        packId = packId,
        iconFile = file,
        emojis = emojis,
        name = media?.name.orEmpty(),
        animated = media?.animated
    )

    /**
     * Adds what [snapshot] holds and the device does not: packs are matched by uuid, pictures too.
     * Returns the number of packs added, counting new loose pictures as one more.
     */
    context(context: Context)
    suspend fun importSnapshot(snapshot: BackupSnapshot): Int = withContext(Dispatchers.IO) {
        val known = Database.getPacksBlocking().map { it.pack.uuid }.toMutableSet()
        val stickers = snapshot.stickers.entries.groupBy { it.key.packId }
        var added = 0

        snapshot.packs.forEach { (meta, trayBytes) ->
            val library = meta.id.toString() == LIBRARY_UUID
            if (!library && !known.add(meta.id.toString())) return@forEach

            var newPictures = 0
            val ids = stickers[meta.id].orEmpty().mapNotNull { (sticker, bytes) ->
                Database.mediaByUuid(sticker.id.toString())?.id ?: StickerRepository.addMedia(
                    bytes = bytes,
                    emojis = sticker.emojis,
                    name = sticker.name,
                    uuid = sticker.id.toString(),
                    animated = sticker.animated
                )?.also { newPictures++ }?.id
            }
            if (library) {
                if (newPictures > 0) added++
                return@forEach
            }

            val restored = StickerRepository.restorePack(
                pack = StickerPack(
                    name = meta.name,
                    publisher = meta.author,
                    trayImageFile = "",
                    publisherEmail = meta.email,
                    publisherWebsite = meta.website,
                    privacyPolicyWebsite = meta.privacyPolicy,
                    licenseAgreementWebsite = meta.licenseAgreement,
                    imageDataVersion = meta.version,
                    avoidCache = meta.avoidCache,
                    uuid = meta.id.toString()
                ),
                trayBytes = trayBytes,
                mediaIds = ids
            )
            if (restored != null) added++
        }
        added
    }

    context(context: Context)
    suspend fun BackupScope.backup(
        destination: Uri,
        author: String
    ) = withContext(Dispatchers.IO) {
        val failure = runCatching {
            destination.useAsOutput(MIME_TYPE) { output ->
                val packs = Database.getPacksBlocking()
                buildBackup(packs, author, looseMedia(packs, Database.libraryBlocking())).inputStream().copyTo(output)
            }
        }.exceptionOrNull()
        failure?.printStackTrace()
        toast(if (failure == null) R.string.backup_saved else R.string.backup_failed)
    }

    context(context: Context)
    suspend fun BackupScope.restore(
        source: Uri
    ) = withContext(Dispatchers.IO) {
        val result = runCatching {
            val backup = source.useAsInput(MIME_TYPE) { input -> Backup.restore(input) }
            if (backup == null) null else importSnapshot(backup)
        }
        result.exceptionOrNull()?.printStackTrace()
        val added = result.getOrNull()
        when {
            added == null -> toast(R.string.backup_restore_failed)
            added == 0 -> toast(R.string.backup_restore_none)
            else -> toast(context.getString(R.string.backup_restored_count, added))
        }
    }

    context(context: Context)
    private suspend fun toast(@androidx.annotation.StringRes message: Int) = toast(context.getString(message))

    context(context: Context)
    private suspend fun toast(message: String) = withContext(Dispatchers.Main) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
