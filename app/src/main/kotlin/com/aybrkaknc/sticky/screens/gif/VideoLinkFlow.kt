package com.aybrkaknc.sticky.screens.gif

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.util.navigateTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private class LinkVideo(val link: String, val stream: String, val durationMs: Long)

/**
 * From a video link to the GIF editor: reads the video, lets the user pick a range on a preview,
 * downloads only that range and opens the editor. [knownMs] is the length when the caller has it (else 0).
 * [onDismiss] runs when the user backs out or it fails; [onDone] runs after the editor is opened.
 */
@Composable
fun VideoLinkFlow(
    packId: Long,
    link: String,
    knownMs: Long,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    onClip: ((Uri, Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var video by remember { mutableStateOf<LinkVideo?>(null) }
    var busy by remember { mutableStateOf<Float?>(-1f) }
    var busyLabel by remember { mutableStateOf(R.string.gif_url_fetching) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun fail(e: Exception) {
        Toast.makeText(context, VideoSource.errorMessage(e), Toast.LENGTH_LONG).show()
        onDismiss()
    }

    LaunchedEffect(link) {
        job = scope.launch {
            try {
                val stream = VideoSource.previewStream(context, link)
                val length = if (knownMs > 0) knownMs else VideoSource.length(context, link, stream)
                busy = null
                if (length > 0) video = LinkVideo(link, stream, length)
                else {
                    Toast.makeText(context, R.string.gif_url_failed, Toast.LENGTH_LONG).show()
                    onDismiss()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    video?.let { pick ->
        VideoRangePicker(
            source = pick.stream,
            durationMs = pick.durationMs,
            onDismiss = onDismiss,
            onConfirm = { from, to ->
                video = null
                busyLabel = R.string.gif_url_downloading
                busy = 0f
                job = scope.launch {
                    try {
                        val file = VideoSource.download(context, pick.link, from, to) { busy = it }
                        busy = null
                        if (onClip != null) {
                            onClip(Uri.fromFile(file), to - from)
                            return@launch
                        }
                        navigator.navigateTo(
                            GifEditorScreenDestination(
                                packId = packId,
                                kind = GifSourceKind.VIDEO.name,
                                uris = Uri.fromFile(file).toString(),
                                startMs = 0,
                                endMs = to - from,
                                photoMs = 500,
                                link = link
                            )
                        )
                        onDone()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        fail(e)
                    }
                }
            }
        )
    }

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
                    VideoSource.cancel()
                    onDismiss()
                }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
