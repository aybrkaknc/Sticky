@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aybrkaknc.sticky.screens.gif

import com.aybrkaknc.sticky.ui.components.DialogButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import com.aybrkaknc.sticky.ui.components.StickySheet
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.aybrkaknc.sticky.ui.components.StickyDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.videoDurationMs
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.util.navigateTo
import kotlin.math.roundToInt

private const val MAX_PHOTOS = 30
private const val MIN_PHOTO_MS = 100f
private const val MAX_PHOTO_MS = 2000f
private const val DEFAULT_PHOTO_MS = 500f

private class VideoPick(val uri: Uri, val durationMs: Long)

/** The choices for adding an animation to a GIF pack: one sheet, then a small follow-up dialog when needed. */
@Composable
fun GifSourceSheet(packId: Long, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var video by remember { mutableStateOf<VideoPick?>(null) }
    var photos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var askLink by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf<Pair<String, Long>?>(null) }

    fun open(kind: GifSourceKind, uris: List<Uri>, startMs: Long = 0, endMs: Long = 0, photoMs: Int = 500) {
        navigator.navigateTo(
            GifEditorScreenDestination(
                packId = packId,
                kind = kind.name,
                uris = uris.joinToString("\n"),
                startMs = startMs,
                endMs = endMs,
                photoMs = photoMs
            )
        )
        onDismiss()
    }

    // One picker for everything: several photos make a slideshow, a single item is a video or a ready GIF.
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val images = uris.filter { context.contentResolver.getType(it)?.startsWith("video/") != true }
        if (uris.size > 1 && images.size > 1) {
            photos = images
            return@rememberLauncherForActivityResult
        }
        val uri = images.firstOrNull() ?: uris.first()
        if (uri !in images) {
            val length = videoDurationMs(context, uri)
            if (length > 0) video = VideoPick(uri, length)
            else Toast.makeText(context, R.string.gif_video_failed, Toast.LENGTH_SHORT).show()
        } else open(GifSourceKind.ANIMATED, listOf(uri))
    }

    video?.let { pick ->
        VideoRangePicker(
            source = pick.uri.toString(),
            durationMs = pick.durationMs,
            onDismiss = { video = null },
            onConfirm = { from, to ->
                video = null
                open(GifSourceKind.VIDEO, listOf(pick.uri), from, to)
            }
        )
    }

    if (askLink) VideoUrlSheet(onDismiss = { askLink = false }, onPick = { url, ms ->
        askLink = false
        link = url to ms
    })

    link?.let { (url, ms) ->
        VideoLinkFlow(packId, url, ms, onDismiss = { link = null }, onDone = { link = null; onDismiss() })
    }

    if (photos.isNotEmpty()) {
        var perPhoto by remember { mutableFloatStateOf(DEFAULT_PHOTO_MS) }
        StickyDialog(
            onDismissRequest = { photos = emptyList() },
            title = stringResource(R.string.gif_photo_title),
            badge = Icons.Filled.Settings,
            text = {
                Column {
                    Text("%.1f s".format(perPhoto / 1000f))
                    Slider(
                        value = perPhoto,
                        onValueChange = { perPhoto = (it / 100f).roundToInt() * 100f },
                        valueRange = MIN_PHOTO_MS..MAX_PHOTO_MS
                    )
                }
            },
            confirmButton = {
                DialogButton(text = stringResource(R.string.gif_continue), onClick = {
                    val chosen = photos
                    photos = emptyList()
                    open(GifSourceKind.PHOTOS, chosen, photoMs = perPhoto.roundToInt())
                })
            },
            dismissButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { photos = emptyList() }) }
        )
    }

    StickySheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)
        ) {
            Text(text = stringResource(R.string.gif_source_title), style = MaterialTheme.typography.titleMedium)
            StickyButton(
                text = stringResource(R.string.gif_source_gallery),
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                modifier = Modifier.fillMaxWidth()
            )
            StickyButton(
                text = stringResource(R.string.gif_source_url),
                secondary = true,
                onClick = { askLink = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
