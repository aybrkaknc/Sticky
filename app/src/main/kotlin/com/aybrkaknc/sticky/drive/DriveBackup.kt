package com.aybrkaknc.sticky.drive

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.backup.Backup
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.BackupRepository
import com.aybrkaknc.sticky.stickers.animated.AnimWebp
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.util.resolveStickerImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class SyncState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val fraction: Float = 0f,
    val failed: List<String> = emptyList()
)

data class RemotePack(
    val folder: DriveFile,
    val uuid: String,
    val name: String,
    val zipId: String?,
    val zipSize: Long = 0,
    val modified: Long = 0,
    val stickerCount: Int = 0,
    /** The first sticker's PNG, used as the preview. */
    val previewId: String? = null
)

/** Keeps every pack as a zip plus viewable PNGs in a visible `Sticky` folder of the user's Drive. */
object DriveBackup {
    private const val LIBRARY_FOLDER = "Library"
    private const val ROOT_NAME = "Sticky"
    private const val KEY_PACK = "packUuid"
    private const val KEY_KIND = "kind"
    private const val KIND_ZIP = "zip"
    private const val KIND_PNG_DIR = "png"
    private const val ZIP_MIME = "application/zip"
    private const val PNG_MIME = "image/png"
    private const val AUTHOR = "sticky drive backup"
    private const val UUID_PREFIX_LENGTH = 8
    private val FOLDER_SUFFIX = Regex(" \\[[0-9a-fA-F]{8}\\]$")

    private val mutex = Mutex()
    private val _state = MutableStateFlow(SyncState())
    val state = _state.asStateFlow()

    private fun syncPrefs(context: Context) = context.getSharedPreferences("drive_sync", Context.MODE_PRIVATE)

    private fun signature(pack: StickerPackWithStickers) = "${pack.pack.imageDataVersion}:${pack.stickers.size}"

    private suspend fun rootFolder(api: DriveApi, create: Boolean): DriveFile? =
        api.findRootFolder(ROOT_NAME) ?: if (create) api.createFolder(ROOT_NAME, null) else null

    /** Uploads every pack that changed since the last successful sync. Throws only for global failures. */
    suspend fun syncAll(context: Context, token: String) = mutex.withLock {
        _state.value = SyncState(running = true)
        val failed = mutableListOf<String>()
        var pendingCount = 0
        try {
            val api = DriveApi(token)
            val packs = withContext(Dispatchers.IO) { Database.getPacksBlocking() }
            val root = rootFolder(api, create = true) ?: return@withLock
            val remote = api.list(root.id).filter { it.isFolder }.associateBy { it.properties[KEY_PACK] }
            val prefs = syncPrefs(context)

            val pending = packs.filter {
                remote[it.pack.uuid] == null || prefs.getString(it.pack.uuid, null) != signature(it)
            }
            val loose = BackupRepository.looseMedia(packs, withContext(Dispatchers.IO) { Database.libraryBlocking() })
            val librarySignature = loose.joinToString { "${it.uuid}:${it.fileName}:${it.name}" }.hashCode().toString()
            val libraryPending = loose.isNotEmpty() && (
                remote[BackupRepository.LIBRARY_UUID] == null ||
                    prefs.getString(BackupRepository.LIBRARY_UUID, null) != librarySignature
                )

            pendingCount = pending.size + if (libraryPending) 1 else 0
            _state.value = SyncState(running = true, total = pendingCount)
            pending.forEachIndexed { index, pack ->
                var steps = 0
                val units = 1 + pack.stickers.size
                try {
                    syncPack(context, api, root.id, remote[pack.pack.uuid], pack) {
                        steps++
                        _state.value = SyncState(
                            running = true,
                            done = index,
                            total = pendingCount,
                            fraction = steps / units.toFloat(),
                            failed = failed.toList()
                        )
                    }
                    prefs.edit().putString(pack.pack.uuid, signature(pack)).apply()
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    e.printStackTrace()
                    failed += pack.pack.name
                }
                _state.value = SyncState(running = true, done = index + 1, total = pendingCount, failed = failed.toList())
            }
            if (libraryPending) {
                try {
                    syncLibrary(context, api, root.id, remote[BackupRepository.LIBRARY_UUID], loose)
                    prefs.edit().putString(BackupRepository.LIBRARY_UUID, librarySignature).apply()
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    e.printStackTrace()
                    failed += LIBRARY_FOLDER
                }
            }
        } finally {
            _state.value = SyncState(done = pendingCount - failed.size, total = pendingCount, failed = failed.toList())
        }
        if (failed.isEmpty()) {
            DrivePreferences.lastSync = System.currentTimeMillis()
            DrivePreferences.lastError = ""
        } else {
            DrivePreferences.lastError = failed.joinToString()
        }
    }

    private suspend fun syncLibrary(context: Context, api: DriveApi, rootId: String, existing: DriveFile?, loose: List<Media>) {
        val folder = existing ?: api.createFolder(LIBRARY_FOLDER, rootId, mapOf(KEY_PACK to BackupRepository.LIBRARY_UUID))
        val zip = withContext(Dispatchers.IO) { with(context) { BackupRepository.buildBackup(emptyList(), AUTHOR, loose) } }
        api.upload(
            name = "$LIBRARY_FOLDER.zip",
            mime = ZIP_MIME,
            bytes = zip,
            parentId = folder.id,
            existingId = api.list(folder.id).firstOrNull { it.properties[KEY_KIND] == KIND_ZIP }?.id,
            properties = mapOf(KEY_KIND to KIND_ZIP)
        )
    }

    private suspend fun syncPack(
        context: Context,
        api: DriveApi,
        rootId: String,
        existing: DriveFile?,
        pack: StickerPackWithStickers,
        onStep: () -> Unit
    ) {
        val folderName = "${pack.pack.name.safeName()} [${pack.pack.uuid.take(UUID_PREFIX_LENGTH)}]"
        val folder = existing ?: api.createFolder(folderName, rootId, mapOf(KEY_PACK to pack.pack.uuid))
        if (existing != null && existing.name != folderName) api.rename(existing.id, folderName)

        val children = api.list(folder.id)
        val zip = withContext(Dispatchers.IO) { with(context) { BackupRepository.buildBackup(listOf(pack), AUTHOR) } }
        api.upload(
            name = "${pack.pack.name.safeName()}.zip",
            mime = ZIP_MIME,
            bytes = zip,
            parentId = folder.id,
            existingId = children.firstOrNull { it.properties[KEY_KIND] == KIND_ZIP }?.id,
            properties = mapOf(KEY_KIND to KIND_ZIP)
        )
        onStep()

        val pngDir = children.firstOrNull { it.properties[KEY_KIND] == KIND_PNG_DIR }
            ?: api.createFolder("png", folder.id, mapOf(KEY_KIND to KIND_PNG_DIR))
        val oldPngs = api.list(pngDir.id).associateBy { it.name }
        val used = mutableSetOf<String>()
        pack.stickers.forEachIndexed { index, sticker ->
            val name = "%02d.png".format(index + 1)
            used += name
            val png = withContext(Dispatchers.IO) { context.resolveStickerImage(sticker.imageFileName).toPng() }
            if (png != null) api.upload(name, PNG_MIME, png, pngDir.id, oldPngs[name]?.id)
            onStep()
        }
        oldPngs.filterKeys { it !in used }.values.forEach { api.trash(it.id) }
    }

    suspend fun listRemote(token: String): List<RemotePack> = coroutineScope {
        val api = DriveApi(token)
        val root = rootFolder(api, create = false) ?: return@coroutineScope emptyList()
        api.list(root.id).filter { it.isFolder }.map { folder ->
            async {
                val uuid = folder.properties[KEY_PACK] ?: return@async null
                val children = api.list(folder.id)
                val zip = children.firstOrNull { it.properties[KEY_KIND] == KIND_ZIP }
                val pngs = children.firstOrNull { it.properties[KEY_KIND] == KIND_PNG_DIR }
                    ?.let { api.list(it.id) }.orEmpty().sortedBy { it.name }
                RemotePack(
                    folder = folder,
                    uuid = uuid,
                    name = folder.name.replace(FOLDER_SUFFIX, ""),
                    zipId = zip?.id,
                    zipSize = zip?.size ?: 0,
                    modified = zip?.modified ?: folder.modified,
                    stickerCount = pngs.size,
                    previewId = pngs.firstOrNull()?.id
                )
            }
        }.awaitAll().filterNotNull().sortedBy { it.name.lowercase() }
    }

    /** The bytes of a Drive file, such as a preview PNG. */
    suspend fun download(token: String, id: String): ByteArray = DriveApi(token).download(id)

    /** Restores [remote] unless a pack with the same uuid is already on the device. Returns packs added. */
    suspend fun restore(context: Context, token: String, remote: RemotePack): Int {
        val zipId = remote.zipId ?: return 0
        val bytes = DriveApi(token).download(zipId)
        val snapshot = withContext(Dispatchers.IO) { Backup.restore(bytes.inputStream()) }
        return with(context) { BackupRepository.importSnapshot(snapshot) }
    }

    suspend fun trashRemote(token: String, remote: RemotePack) = DriveApi(token).trash(remote.folder.id)

    private fun String.safeName() = replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "pack" }

    private fun firstFrame(file: java.io.File): Bitmap? {
        if (!isAnimatedWebp(file)) return null
        val handle = AnimWebp.decoderCreate(file.readBytes())
        if (handle == 0L) return null
        try {
            val info = AnimWebp.decoderInfo(handle)
            val pixels = IntArray(info[0] * info[1])
            if (AnimWebp.decoderNext(handle, pixels) < 0) return null
            return Bitmap.createBitmap(pixels, info[0], info[1], Bitmap.Config.ARGB_8888)
        } finally {
            AnimWebp.decoderRelease(handle)
        }
    }

    private fun java.io.File.toPng(): ByteArray? {
        val bitmap = firstFrame(this) ?: BitmapFactory.decodeFile(path) ?: return null
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}
