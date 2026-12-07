@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.gif

import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.ui.components.StickySheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.ui.components.StickySearchField
import com.aybrkaknc.sticky.stickers.animated.YouTubeResult
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.bumptech.glide.integration.compose.GlideImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val PAGE = 10
private const val MAX_RESULTS = 30
private const val SITES = "YouTube · X · 9gag · Imgur · Reddit · TikTok · Instagram"

/** Search YouTube, or paste a link from any supported site. [onPick] gets the video link and its length in ms when the search knew it (else 0). */
@Composable
fun VideoUrlSheet(onDismiss: () -> Unit, onPick: (url: String, durationMs: Long) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<YouTubeResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var limit by remember { mutableIntStateOf(PAGE) }
    var job by remember { mutableStateOf<Job?>(null) }

    val clipLink = remember {
        context.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.let(VideoSource::extractUrl)
    }

    DisposableEffect(Unit) { onDispose { VideoSource.cancelSearch() } }

    fun run(newLimit: Int) {
        val text = query.trim()
        if (text.isEmpty()) return
        if (VideoSource.isLink(text)) {
            onPick(text, 0)
            return
        }
        job?.cancel()
        VideoSource.cancelSearch()
        limit = newLimit
        loading = true
        failed = false
        job = scope.launch {
            try {
                results = VideoSource.search(context, text, newLimit)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                com.aybrkaknc.sticky.util.AppLog.log("search", "failed: $text", e)
                failed = true
                results = emptyList()
            }
            searched = true
            loading = false
        }
    }

    StickySheet(onDismissRequest = onDismiss, modifier = modifier, fullHeight = true) {
        Column(Modifier.fillMaxWidth().fillMaxSize(0.9f).padding(horizontal = 16.dp)) {
            StickySearchField(
                value = query,
                onValueChange = { query = it },
                hint = stringResource(R.string.gif_yt_search_hint),
                onSearch = { if (query.isNotBlank() && !loading) run(PAGE) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            clipLink?.let { clip ->
                StickyCard(onClick = { onPick(clip, 0) }, contentModifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.gif_clip_use) + ": " + clip.removePrefix("https://").removePrefix("http://"),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(
                text = SITES,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            when {
                loading && results.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                results.isEmpty() -> if (searched) Text(
                    text = stringResource(if (failed) R.string.gif_url_failed else R.string.gif_yt_no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f, fill = false)) {
                    items(results, key = { it.url }) { result ->
                        ResultCard(result) { onPick(result.url, result.durationSec * 1000L) }
                    }
                    item {
                        if (loading) Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else if (results.size >= limit && limit < MAX_RESULTS) StickyTextButton(
                            onClick = { run(limit + PAGE) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.gif_yt_more)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(result: YouTubeResult, onClick: () -> Unit) {
    StickyCard(onClick = onClick, contentModifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 120.dp, height = 68.dp).clip(RoundedCornerShape(8.dp))) {
                GlideImage(
                    model = result.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (result.durationSec > 0) Text(
                    text = "%d:%02d".format(result.durationSec / 60, result.durationSec % 60),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(result.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    result.channel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
