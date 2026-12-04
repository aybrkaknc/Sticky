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

    context(context: Context)
    fun buildBackup(packs: List<StickerPackWithStickers>, author: String): ByteArray = Backup.backup(
        meta = Manifest.Meta(
            author = author,
            date = System.currentTimeMillis()
        ),
        packs = packs.associate {
            Pack.Meta(
                id = UUID.fromString(it.pack.uuid),
                name = it.pack.name,
                author = it.pack.publisher,
                iconFile = it.pack.trayImageFile,
                email = it.pack.publisherEmail,
                website = it.pack.publisherWebsite,
                privacyPolicy = it.pack.privacyPolicyWebsite,
                licenseAgreement = it.pack.licenseAgreementWebsite,
                version = it.pack.imageDataVersion,
                avoidCache = it.pack.avoidCache,
                animated = it.pack.animatedStickerPack,
                appStoreLink = it.pack.iosAppStoreLink,
                playStoreLink = it.pack.androidPlayStoreLink
            ) to context.resolveStickerImage(it.pack.trayImageFile)
        },
        stickers = packs.flatMap { pack ->
            pack.stickers.map {
                Sticker.Meta(
                    id = UUID.randomUUID(),
                    packId = UUID.fromString(pack.pack.uuid),
                    iconFile = it.imageFileName,
                    emojis = it.emojis
                ) to context.resolveStickerImage(it.imageFileName)
            }
        }.toMap()
    )

    /** Adds every pack of [snapshot] that is not on the device yet (matched by uuid) and returns how many were added. */
    context(context: Context)
    suspend fun importSnapshot(snapshot: BackupSnapshot): Int = withContext(Dispatchers.IO) {
        val known = Database.getPacksBlocking().map { it.pack.uuid }.toMutableSet()
        val stickers = snapshot.stickers.entries.groupBy { it.key.packId }
        var added = 0

        snapshot.packs.forEach { (meta, trayBytes) ->
            if (!known.add(meta.id.toString())) return@forEach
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
                    animatedStickerPack = meta.animated,
                    uuid = meta.id.toString()
                ),
                trayBytes = trayBytes,
                stickers = stickers[meta.id].orEmpty().map { it.key.emojis to it.value }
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
                buildBackup(StickerRepository.packs.value, author).inputStream().copyTo(output)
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
