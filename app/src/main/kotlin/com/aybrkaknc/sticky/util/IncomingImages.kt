package com.aybrkaknc.sticky.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import java.io.File

private const val MAX_INCOMING = 10

/**
 * Images other apps share to Sticky. They are copied into the cache first, because the sender's
 * permission to read them ends with the share and the editor may open them much later.
 */
object IncomingImages {
    var uris by mutableStateOf<List<Uri>>(emptyList())
        private set

    /** Set when the share is one GIF, animated WebP or video, which belongs in the GIF editor. */
    var animatedKind by mutableStateOf<GifSourceKind?>(null)
        private set

    /** A video link shared as text (TikTok, Twitter/X, Instagram, YouTube...). */
    var link by mutableStateOf<String?>(null)
        private set

    fun handle(context: Context, intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.streamUri() == null) {
            val url = intent.getStringExtra(Intent.EXTRA_TEXT)?.let(VideoSource::extractUrl)
            AppLog.log("share", "text received, link: $url")
            if (url != null) link = url
            intent.action = null
            return
        }
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(intent.streamUri())
            Intent.ACTION_SEND_MULTIPLE -> intent.streamUris()
            else -> return
        }.take(MAX_INCOMING)
        if (shared.isEmpty()) return

        val folder = File(context.cacheDir, "incoming").apply { deleteRecursively(); mkdirs() }
        val copies = shared.mapIndexedNotNull { index, uri ->
            runCatching {
                val target = File(folder, "image_$index")
                context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
                Uri.fromFile(target)
            }.getOrNull()
        }
        if (copies.isNotEmpty()) {
            animatedKind = if (shared.size == 1) {
                val type = context.contentResolver.getType(shared[0]).orEmpty()
                when {
                    type.startsWith("video/") -> GifSourceKind.VIDEO
                    type == "image/gif" -> GifSourceKind.ANIMATED
                    type == "image/webp" && isAnimatedWebp(File(copies[0].path.orEmpty())) -> GifSourceKind.ANIMATED
                    else -> null
                }
            } else null
            uris = copies
            AppLog.log("share", "files received: ${copies.size}, kind: $animatedKind")
        }
        intent.action = null
    }

    /** Hands the images to the editor and forgets them here. */
    fun take(): List<Uri> {
        if (held.isNotEmpty()) return held.also { held = emptyList() }
        return uris.also { uris = emptyList(); animatedKind = null }
    }

    /** Pictures picked inside the app, kept apart so the home page does not treat them as a share. */
    private var held: List<Uri> = emptyList()

    fun hold(picked: List<Uri>) {
        held = picked
    }

    fun takeLink(): String? = link.also { link = null }

    fun dismiss() {
        uris = emptyList()
        animatedKind = null
        link = null
    }
}

@Suppress("DEPRECATION")
private fun Intent.streamUri(): Uri? = getParcelableExtra(Intent.EXTRA_STREAM)

@Suppress("DEPRECATION")
private fun Intent.streamUris(): List<Uri> = getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
