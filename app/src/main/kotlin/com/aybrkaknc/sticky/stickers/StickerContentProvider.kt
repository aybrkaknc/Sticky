package com.aybrkaknc.sticky.stickers

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.DependencyGraph
import com.aybrkaknc.sticky.models.Sticker
import com.aybrkaknc.sticky.models.StickerPack
import com.aybrkaknc.sticky.stickers.whatsapp.METADATA
import com.aybrkaknc.sticky.stickers.whatsapp.METADATA_CODE
import com.aybrkaknc.sticky.stickers.whatsapp.METADATA_CODE_FOR_SINGLE_PACK
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS_ASSET
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS_ASSET_CODE
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS_CODE
import com.aybrkaknc.sticky.stickers.whatsapp.STICKERS_FOLDER
import com.aybrkaknc.sticky.stickers.whatsapp.STICKER_APP_AUTHORITY

private val contentProviderScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

val stickerPacks by lazy {
    Database.getPacks()
        .cancellable()
        .distinctUntilChanged()
        .stateIn(
            scope = contentProviderScope,
            started = SharingStarted.Eagerly,
            initialValue = listOf()
        )
}

class StickerContentProvider : ContentProvider() {
    private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH)

    override fun onCreate() = runCatching {
        if (!STICKER_APP_AUTHORITY.startsWith(context!!.packageName))
            error("Invalid authority $STICKER_APP_AUTHORITY")

        DependencyGraph.postInit(context!!.applicationContext as Application)

        uriMatcher.addURI(STICKER_APP_AUTHORITY, METADATA, METADATA_CODE)
        uriMatcher.addURI(
            STICKER_APP_AUTHORITY,
            "$METADATA/*",
            METADATA_CODE_FOR_SINGLE_PACK
        )
        uriMatcher.addURI(STICKER_APP_AUTHORITY, "$STICKERS/*", STICKERS_CODE)
        uriMatcher.addURI(STICKER_APP_AUTHORITY, "$STICKERS_ASSET/*/*", STICKERS_ASSET_CODE)

        // Warms up the flow that the UI reads.
        contentProviderScope.launch {
            DependencyGraph.awaitInitialization()
            stickerPacks
        }

        runBlocking { DependencyGraph.awaitInitialization() }
    }.isSuccess

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor = when (uriMatcher.match(uri)) {
        METADATA_CODE -> uri.asPackList
        METADATA_CODE_FOR_SINGLE_PACK -> uri.asPack
        STICKERS_CODE -> uri.asStickers
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    @JvmName("packsToCursor")
    private fun List<StickerPack>.toCursor(uri: Uri): Cursor {
        val matrix = MatrixCursor(
            arrayOf(
                "sticker_pack_identifier",
                "sticker_pack_name",
                "sticker_pack_publisher",
                "sticker_pack_icon",
                "android_play_store_link",
                "ios_app_download_link",
                "sticker_pack_publisher_email",
                "sticker_pack_publisher_website",
                "sticker_pack_privacy_policy_website",
                "sticker_pack_license_agreement_website",
                "image_data_version",
                "whatsapp_will_not_cache_stickers",
                "animated_sticker_pack"
            )
        )

        forEach { pack ->
            matrix.newRow().apply {
                add(pack.id.toString())
                add(pack.name)
                add(pack.publisher)
                add(pack.trayImageFile)
                add(pack.androidPlayStoreLink)
                add(pack.iosAppStoreLink)
                add(pack.publisherEmail)
                add(pack.publisherWebsite)
                add(pack.privacyPolicyWebsite)
                add(pack.licenseAgreementWebsite)
                add(pack.imageDataVersion.toString())
                add(if (pack.avoidCache) 1 else 0)
                add(if (pack.animatedStickerPack) 1 else 0)
            }
        }
        matrix.setNotificationUri(context!!.contentResolver, uri)
        return matrix
    }

    @JvmName("stickersToCursor")
    private fun List<Sticker>.toCursor(uri: Uri): Cursor {
        val matrix = MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji"))
        forEach {
            matrix.addRow(arrayOf(it.imageFileName, it.emojis.joinToString(separator = ",")))
        }
        matrix.setNotificationUri(context!!.contentResolver, uri)
        return matrix
    }

    // Read the database directly: right after a cold start the stickerPacks flow is still empty.
    private val Uri.asPackList
        get() = Database.getPacksBlocking()
            .map { it.pack }
            .toCursor(this)

    private val Uri.asPack
        get() = Database.getPacksBlocking()
            .firstOrNull { it.pack.id.toString() == lastPathSegment }
            ?.let { listOf(it.pack) }
            .orEmpty()
            .toCursor(this)

    private val Uri.asStickers
        get() = Database.getPacksBlocking()
            .firstOrNull { it.pack.id.toString() == lastPathSegment }?.stickers?.toCursor(this)
            ?: listOf<Sticker>().toCursor(this)

    override fun getType(uri: Uri) = when (uriMatcher.match(uri)) {
        METADATA_CODE -> "vnd.android.cursor.dir/vnd.$STICKER_APP_AUTHORITY.$METADATA"
        METADATA_CODE_FOR_SINGLE_PACK -> "vnd.android.cursor.item/vnd.$STICKER_APP_AUTHORITY.$METADATA"
        STICKERS_CODE -> "vnd.android.cursor.dir/vnd.$STICKER_APP_AUTHORITY.$STICKERS"
        STICKERS_ASSET_CODE -> "image/webp"
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    @Suppress("ReturnCount")
    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (uriMatcher.match(uri) != STICKERS_ASSET_CODE) return null
        val (fileName, identifier) = uri.pathSegments.reversed()

        val id = identifier.toLongOrNull() ?: return null
        // The provider is exported: only serve files that belong to the pack.
        val pack = Database.getPacksBlocking().firstOrNull { it.pack.id == id } ?: return null
        if (fileName != pack.pack.trayImageFile && pack.stickers.none { it.imageFileName == fileName })
            return null

        return AssetFileDescriptor(
            /* fd = */ ParcelFileDescriptor.open(
                /* file = */ context!!.filesDir.resolve(STICKERS_FOLDER).resolve(fileName),
                /* mode = */ ParcelFileDescriptor.MODE_READ_ONLY
            ),
            /* startOffset = */ 0,
            /* length = */ AssetFileDescriptor.UNKNOWN_LENGTH
        )
    }

    override fun insert(uri: Uri, values: ContentValues?) = error("Unsupported")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) =
        error("Unsupported")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ) = error("Unsupported")
}
