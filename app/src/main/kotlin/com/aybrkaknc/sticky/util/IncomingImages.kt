package com.aybrkaknc.sticky.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

private const val MAX_INCOMING = 10

/**
 * Images other apps share to Sticky. They are copied into the cache first, because the sender's
 * permission to read them ends with the share and the editor may open them much later.
 */
object IncomingImages {
    var uris by mutableStateOf<List<Uri>>(emptyList())
        private set

    fun handle(context: Context, intent: Intent?) {
        if (intent == null) return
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
        if (copies.isNotEmpty()) uris = copies
        intent.action = null
    }

    /** Hands the images to the editor and forgets them here. */
    fun take(): List<Uri> = uris.also { uris = emptyList() }

    fun dismiss() {
        uris = emptyList()
    }
}

@Suppress("DEPRECATION")
private fun Intent.streamUri(): Uri? = getParcelableExtra(Intent.EXTRA_STREAM)

@Suppress("DEPRECATION")
private fun Intent.streamUris(): List<Uri> = getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
