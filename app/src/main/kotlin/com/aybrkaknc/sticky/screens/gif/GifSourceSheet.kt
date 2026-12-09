@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.gif

import java.util.Locale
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.ui.components.StickySearchField
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.videoDurationMs
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import com.aybrkaknc.sticky.stickers.animated.GifResult
import com.aybrkaknc.sticky.stickers.animated.GifSearch
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import com.aybrkaknc.sticky.ui.components.StickerTitle
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.bumptech.glide.integration.compose.GlideImage
import com.aybrkaknc.sticky.util.navigateTo
import kotlin.math.roundToInt

private const val MAX_PHOTOS = 30
private const val MIN_PHOTO_MS = 100f
private const val MAX_PHOTO_MS = 2000f
private const val DEFAULT_PHOTO_MS = 500f

private class VideoPick(val uri: Uri, val durationMs: Long)

/** The choices for adding an animation to a GIF pack: one sheet, then a small follow-up dialog when needed. */
@Composable
fun GifSourceSheet(packId: Long, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var video by remember { mutableStateOf<VideoPick?>(null) }
    var photos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var readyUri by remember { mutableStateOf<Uri?>(null) }
    var askLink by remember { mutableStateOf(false) }
    var askSearch by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var query by remember { mutableStateOf("") }
    var popular by remember { mutableStateOf<List<GifResult>>(emptyList()) }
    val clipLink = remember {
        context.getSystemService(ClipboardManager::class.java)?.primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.let(VideoSource::extractUrl)
    }
    LaunchedEffect(Unit) { popular = runCatching { GifSearch.trending() }.getOrDefault(emptyList()) }

    fun search() {
        val text = query.trim()
        if (text.isEmpty()) return
        if (VideoSource.isLink(text)) link = text to 0L else askSearch = true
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
        } else readyUri = uri
    }

    readyUri?.let { uri ->
        ReadyAnimatedFlow(
            uri = uri,
            packId = packId,
            onEdit = {
                readyUri = null
                open(GifSourceKind.ANIMATED, listOf(uri))
            },
            onFinish = { saved ->
                readyUri = null
                if (saved) onDismiss()
            }
        )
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

    if (askSearch) GifSearchSheet(initialQuery = query.trim(), onDismiss = { askSearch = false }, onPick = { url ->
        askSearch = false
        link = url to 0L
    })

    link?.let { (url, ms) ->
        VideoLinkFlow(packId, url, ms, onDismiss = { link = null }, onFinish = { link = null; onDismiss() })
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

    StickySheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)
        ) {
            StickerTitle(title = stringResource(R.string.gif_add), style = StickyType.B2, strokeWidth = 5.dp, shadowOffset = 3.dp)
            StickySearchField(
                value = query,
                onValueChange = { query = it },
                hint = stringResource(R.string.gif_search_hint),
                onSearch = { search() },
                modifier = Modifier.fillMaxWidth()
            )
            if (popular.isNotEmpty()) {
                Text(text = stringResource(R.string.gif_popular), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    popular.take(POPULAR_COUNT).forEach { item ->
                        StickyCard(
                            onClick = { link = item.link to 0L },
                            modifier = Modifier.weight(1f),
                            contentModifier = Modifier.fillMaxWidth().aspectRatio(1f)
                        ) {
                            GlideImage(model = item.thumb, contentDescription = item.title.ifBlank { null }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
            clipLink?.let { clip ->
                SourceCard(
                    icon = Icons.Filled.Share,
                    title = stringResource(R.string.gif_clip_use),
                    description = clip.removePrefix("https://").removePrefix("http://"),
                    onClick = { link = clip to 0L }
                )
            }
            SourceCard(
                icon = Icons.Filled.Add,
                title = stringResource(R.string.gif_source_gallery),
                description = stringResource(R.string.gif_source_gallery_desc),
                fill = StickyKit.Amber,
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            )
            SourceCard(
                icon = Icons.Filled.PlayArrow,
                title = stringResource(R.string.gif_source_url),
                description = stringResource(R.string.gif_source_url_desc),
                onClick = { askLink = true }
            )
        }
    }
}

private const val POPULAR_COUNT = 4

@Composable
internal fun SourceCard(icon: ImageVector, title: String, description: String, onClick: () -> Unit, fill: Color? = null) {
    val text = if (fill != null) Color.Black else MaterialTheme.colorScheme.onSurface
    StickyCard(
        onClick = onClick,
        fill = fill ?: MaterialTheme.colorScheme.surfaceContainer,
        contentModifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = text, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title.uppercase(Locale.getDefault()), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp), color = text, maxLines = 1)
                Text(description, style = MaterialTheme.typography.bodySmall, color = text.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
