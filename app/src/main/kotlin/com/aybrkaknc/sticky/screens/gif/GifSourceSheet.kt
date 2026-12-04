@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aybrkaknc.sticky.screens.gif

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import com.aybrkaknc.sticky.stickers.animated.YouTubeSource
import com.aybrkaknc.sticky.stickers.animated.videoDurationMs
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.util.navigateTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val MAX_PHOTOS = 30
private const val MIN_PHOTO_MS = 100f
private const val MAX_PHOTO_MS = 2000f
private const val DEFAULT_PHOTO_MS = 500f

private class VideoPick(val uri: Uri?, val durationMs: Long, val youtube: String? = null, val stream: String? = null)

/** The choices for adding an animation to a GIF pack: one sheet, then a small follow-up dialog when needed. */
@Composable
fun GifSourceSheet(packId: Long, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var video by remember { mutableStateOf<VideoPick?>(null) }
    var photos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var askLink by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<Float?>(null) }
    var busyLabel by remember { mutableIntStateOf(R.string.gif_yt_fetching) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun failed(message: Int) {
        busy = null
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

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

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (context.contentResolver.getType(uri)?.startsWith("video/") == true) {
            val length = videoDurationMs(context, uri)
            if (length > 0) video = VideoPick(uri, length)
            else Toast.makeText(context, R.string.gif_video_failed, Toast.LENGTH_SHORT).show()
        } else open(GifSourceKind.ANIMATED, listOf(uri))
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) photos = uris
    }

    video?.let { pick ->
        VideoRangePicker(
            source = pick.stream ?: pick.uri.toString(),
            durationMs = pick.durationMs,
            onDismiss = { video = null },
            onConfirm = { from, to ->
                video = null
                val link = pick.youtube
                if (link == null) open(GifSourceKind.VIDEO, listOf(pick.uri!!), from, to)
                else {
                    busyLabel = R.string.gif_yt_downloading
                    busy = 0f
                    job = scope.launch {
                        try {
                            val file = YouTubeSource.download(context, link, from, to) { busy = it }
                            busy = null
                            open(GifSourceKind.VIDEO, listOf(Uri.fromFile(file)), 0, to - from)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed(R.string.gif_yt_failed)
                        }
                    }
                }
            }
        )
    }

    fun pickLink(link: String, knownMs: Long) {
        askLink = false
        busyLabel = R.string.gif_yt_fetching
        busy = -1f
        job = scope.launch {
            try {
                val length = if (knownMs > 0) knownMs else YouTubeSource.info(context, link).durationMs
                val stream = YouTubeSource.previewStream(context, link)
                busy = null
                if (length > 0) video = VideoPick(null, length, link, stream)
                else failed(R.string.gif_yt_failed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(R.string.gif_yt_failed)
            }
        }
    }

    if (askLink) YouTubeSearchSheet(onDismiss = { askLink = false }, onPick = ::pickLink)

    busy?.let { progress ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(busyLabel)) },
            text = {
                if (progress < 0f) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    job?.cancel()
                    YouTubeSource.cancel()
                    busy = null
                }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (photos.isNotEmpty()) {
        var perPhoto by remember { mutableFloatStateOf(DEFAULT_PHOTO_MS) }
        AlertDialog(
            onDismissRequest = { photos = emptyList() },
            title = { Text(stringResource(R.string.gif_photo_title)) },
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
                TextButton(onClick = {
                    val chosen = photos
                    photos = emptyList()
                    open(GifSourceKind.PHOTOS, chosen, photoMs = perPhoto.roundToInt())
                }) { Text(stringResource(R.string.gif_continue)) }
            },
            dismissButton = { TextButton(onClick = { photos = emptyList() }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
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
                text = stringResource(R.string.gif_source_photos),
                secondary = true,
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth()
            )
            StickyButton(
                text = stringResource(R.string.gif_source_youtube),
                secondary = true,
                onClick = { askLink = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
