package com.aybrkaknc.sticky.screens.gif

import androidx.compose.runtime.rememberUpdatedState
import com.aybrkaknc.sticky.ui.components.DialogButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.aybrkaknc.sticky.ui.components.StickyProgress
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import com.aybrkaknc.sticky.ui.components.StickyDialog
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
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
import com.aybrkaknc.sticky.stickers.animated.PreviewStream
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.util.AppLog
import com.aybrkaknc.sticky.util.navigateTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private class LinkVideo(val link: String, val stream: PreviewStream, val durationMs: Long)

/**
 * From a video link to the GIF editor: reads the video, lets the user pick a range on a preview,
 * downloads only that range and opens the editor. [knownMs] is the length when the caller has it (else 0).
 * [onDismiss] runs when the user backs out or it fails; [onFinish] runs after the editor is opened.
 */
@Composable
fun VideoLinkFlow(
    packId: Long,
    link: String,
    knownMs: Long,
    onDismiss: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    onClip: ((Uri, Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    var video by remember { mutableStateOf<LinkVideo?>(null) }
    var busy by remember { mutableStateOf<Float?>(-1f) }
    var busyLabel by remember { mutableStateOf(R.string.gif_url_fetching) }
    var job by remember { mutableStateOf<Job?>(null) }
    var readyGif by remember { mutableStateOf<File?>(null) }

    val currentDismiss by rememberUpdatedState(onDismiss)
    val currentFinish by rememberUpdatedState(onFinish)

    fun fail(e: Exception) {
        AppLog.log("video", "failed: $link", e)
        Toast.makeText(context, VideoSource.errorMessage(e), Toast.LENGTH_LONG).show()
        currentDismiss()
    }

    LaunchedEffect(link) {
        job = scope.launch {
            try {
                AppLog.log("video", "start: $link")
                val gif = VideoSource.gifAddress(link)
                if (gif != null) {
                    AppLog.log("video", "gif image: $gif")
                    val file = VideoSource.downloadGif(context, gif)
                    busy = null
                    readyGif = file
                    return@launch
                }
                val stream = if (VideoSource.streamsDirectly(link)) VideoSource.previewStream(context, link)
                else VideoSource.previewFile(context, link) { busy = it }
                AppLog.log("video", "preview ready: ${stream.url}")
                val length = if (knownMs > 0) knownMs else VideoSource.length(context, link, stream)
                busy = null
                if (length > 0) {
                    AppLog.log("video", "length ${length} ms")
                    video = LinkVideo(link, stream, length)
                } else {
                    AppLog.log("video", "length unknown (0 ms)")
                    Toast.makeText(context, R.string.gif_url_failed, Toast.LENGTH_LONG).show()
                    currentDismiss()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                fail(e)
            }
        }
    }

    readyGif?.let { file ->
        ReadyAnimatedFlow(
            uri = Uri.fromFile(file),
            packId = packId,
            onEdit = {
                readyGif = null
                navigator.navigateTo(
                    GifEditorScreenDestination(
                        packId = packId,
                        kind = GifSourceKind.ANIMATED.name,
                        uris = Uri.fromFile(file).toString(),
                        startMs = 0,
                        endMs = 0,
                        photoMs = 500
                    )
                )
                currentFinish()
            },
            onFinish = { saved ->
                readyGif = null
                if (saved) currentFinish() else currentDismiss()
            }
        )
    }

    video?.let { pick ->
        VideoRangePicker(
            source = pick.stream.url,
            headers = pick.stream.headers,
            durationMs = pick.durationMs,
            onDismiss = onDismiss,
            onConfirm = { from, to ->
                video = null
                busyLabel = R.string.gif_url_downloading
                busy = 0f
                job = scope.launch {
                    try {
                        val file = VideoSource.download(context, pick.link, from, to) { busy = it }
                        AppLog.log("video", "downloaded ${file.length()} bytes, $from-$to ms")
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
                        currentFinish()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                        fail(e)
                    }
                }
            }
        )
    }

    busy?.let { progress ->
        StickyDialog(
            onDismissRequest = {},
            modifier = modifier,
            title = stringResource(busyLabel),
            badge = Icons.Filled.Refresh,
            text = {
                if (progress < 0f) StickyProgress(modifier = Modifier.fillMaxWidth())
                else StickyProgress(progress = { progress }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = {
                    job?.cancel()
                    VideoSource.cancel()
                    onDismiss()
                })
            }
        )
    }
}
