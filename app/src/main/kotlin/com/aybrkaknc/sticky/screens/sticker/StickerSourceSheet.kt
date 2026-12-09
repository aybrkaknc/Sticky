@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.sticker

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.screens.gif.ReadyAnimatedFlow
import com.aybrkaknc.sticky.screens.gif.SourceCard
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.StickerHit
import com.aybrkaknc.sticky.stickers.StickerSearch
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.ui.components.StickerTitle
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickySearchField
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.util.AppLog
import com.aybrkaknc.sticky.util.IncomingImages
import com.aybrkaknc.sticky.util.navigateTo
import com.bumptech.glide.integration.compose.GlideImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

private const val MAX_PICKED = 10
private const val POPULAR_COUNT = 4

/** The picture copied to the clipboard, if there is one. */
private fun clipImage(context: Context): Uri? {
    val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    val uri = clip.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri ?: return null
    return uri.takeIf { context.contentResolver.getType(it)?.startsWith("image/") == true }
}

/** The ways to start a sticker: search ready-made ones, or begin from the gallery, camera or text. */
@Composable
fun StickerSourceSheet(packId: Long, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var askSearch by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var readyUri by remember { mutableStateOf<Uri?>(null) }
    var popular by remember { mutableStateOf<List<StickerHit>>(emptyList()) }
    val clip = remember { clipImage(context) }
    val hasDraft = remember { EditDrafts.exists(context) }
    LaunchedEffect(Unit) { popular = runCatching { StickerSearch.popular(context) }.getOrDefault(emptyList()) }

    fun openEditor(uris: List<Uri> = emptyList(), startText: Boolean = false) {
        if (uris.isNotEmpty()) IncomingImages.hold(uris)
        navigator.navigateTo(CreateNewStickerScreenDestination(packId = packId, startText = startText))
        onDismiss()
    }

    // A single ready-made animation is offered as it is; anything else opens the sticker editor as before.
    fun openPicked(uris: List<Uri>) {
        if (uris.size == 1) readyUri = uris.first() else openEditor(uris)
    }

    fun fetch(link: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                openPicked(listOf(StickerSearch.download(context, link)))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                AppLog.log("sticker", "download failed: $link", e)
                Toast.makeText(context, R.string.sticker_download_failed, Toast.LENGTH_SHORT).show()
            }
            busy = false
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED)) { uris ->
        if (uris.isNotEmpty()) openPicked(uris)
    }
    val photoFile = remember { File(context.cacheDir, "shared").apply { mkdirs() }.resolve("camera.jpg") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) openEditor(listOf(Uri.fromFile(photoFile)))
    }

    readyUri?.let { uri ->
        ReadyAnimatedFlow(
            uri = uri,
            packId = packId,
            onEdit = {
                readyUri = null
                navigator.navigateTo(GifEditorScreenDestination(packId = packId, kind = GifSourceKind.ANIMATED.name, uris = uri.toString()))
                onDismiss()
            },
            onFinish = { saved ->
                readyUri = null
                if (saved) onDismiss()
            },
            onStill = {
                readyUri = null
                openEditor(listOf(uri))
            }
        )
    }

    if (askSearch) StickerSearchSheet(initialQuery = query.trim(), onDismiss = { askSearch = false }, onPick = {
        askSearch = false
        fetch(it)
    })

    StickySheet(onDismissRequest = onDismiss, modifier = modifier, fullHeight = true) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            StickerTitle(title = stringResource(R.string.new_sticker), style = StickyType.B2, strokeWidth = 5.dp, shadowOffset = 3.dp)
            StickySearchField(
                value = query,
                onValueChange = { query = it },
                hint = stringResource(R.string.sticker_search_hint),
                onSearch = {
                    val text = query.trim()
                    if (VideoSource.isLink(text)) fetch(text) else if (text.isNotEmpty()) askSearch = true
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (popular.isNotEmpty()) {
                Text(text = stringResource(R.string.gif_popular), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    popular.take(POPULAR_COUNT).forEach { hit ->
                        StickyCard(
                            onClick = { fetch(hit.full) },
                            modifier = Modifier.weight(1f),
                            contentModifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        ) {
                            GlideImage(model = hit.thumb, contentDescription = hit.title.ifBlank { null }, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                        }
                    }
                }
            }
            if (hasDraft) SourceCard(
                icon = Icons.Filled.Refresh,
                title = stringResource(R.string.sticker_draft),
                description = stringResource(R.string.sticker_draft_desc),
                onClick = { openEditor() }
            )
            clip?.let { picture ->
                SourceCard(
                    icon = Icons.Filled.Share,
                    title = stringResource(R.string.sticker_clip_image),
                    description = stringResource(R.string.sticker_clip_image_desc),
                    onClick = { openEditor(listOf(picture)) }
                )
            }
            SourceCard(
                icon = Icons.Filled.Add,
                title = stringResource(R.string.gif_source_gallery),
                description = stringResource(R.string.sticker_gallery_desc),
                fill = StickyKit.Amber,
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            )
            SourceCard(
                icon = Icons.Filled.Face,
                title = stringResource(R.string.sticker_camera),
                description = stringResource(R.string.take_photo),
                onClick = { camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)) }
            )
            SourceCard(
                icon = Icons.Filled.Create,
                title = stringResource(R.string.sticker_text),
                description = stringResource(R.string.use_text),
                onClick = { openEditor(startText = true) }
            )
        }
    }
}
