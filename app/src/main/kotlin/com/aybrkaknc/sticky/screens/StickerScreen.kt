package com.aybrkaknc.sticky.screens

import com.bumptech.glide.integration.compose.CrossFade
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import com.aybrkaknc.sticky.stickers.shareSticker
import androidx.compose.foundation.clickable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextOverflow
import com.aybrkaknc.sticky.ui.components.DialogButton
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.StickyTextField
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.MAX_STICKER_NAME
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.StickyMenuItem
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.safeBack
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph

@OptIn(ExperimentalGlideComposeApi::class)
@Destination<RootGraph>
@Composable
fun StickerScreen(mediaId: Long, packId: Long = 0L) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    val media by Database.media(mediaId).collectAsState(initial = null)
    val packs by StickerRepository.packs.collectAsState()
    val animated = remember(media?.fileName) {
        media?.let { isAnimatedWebp(context.resolveStickerImage(it.fileName)) } == true
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (renaming) media?.let { current ->
        var name by remember { mutableStateOf(current.name) }
        val save = {
            val trimmed = name.trim()
            renaming = false
            if (trimmed != current.name) scope.launch { StickerRepository.renameMedia(current, trimmed) }
        }
        StickyDialog(
            onDismissRequest = { renaming = false },
            title = stringResource(R.string.sticker_rename_title),
            badge = Icons.Filled.Edit,
            text = {
                StickyTextField(
                    label = stringResource(R.string.sticker_name),
                    value = name,
                    onValueChange = { name = it },
                    maxLength = MAX_STICKER_NAME,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                    onImeAction = { save() }
                )
            },
            confirmButton = { DialogButton(text = stringResource(R.string.save), onClick = { save() }) },
            dismissButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { renaming = false }) }
        )
    }

    if (confirmDelete) ConfirmationDialog(
        title = stringResource(if (packId > 0) R.string.pack_remove_short else R.string.delete_confirmation_title),
        question = if (packId > 0) stringResource(R.string.pack_remove_question, 1)
        else stringResource(R.string.library_delete_question, 1, packs.count { pack -> pack.stickers.any { it.mediaId == mediaId } }),
        confirmButton = stringResource(if (packId > 0) R.string.pack_remove_short else R.string.delete),
        icon = Icons.Filled.Delete,
        danger = true,
        onDismiss = { confirmed ->
            confirmDelete = false
            val current = media
            if (confirmed && current != null) {
                val entries = packs.firstOrNull { it.pack.id == packId }?.stickers.orEmpty().filter { it.mediaId == mediaId }
                scope.launch {
                    with(context) {
                        if (packId > 0) StickerRepository.removeFromPack(entries) else StickerRepository.deleteMedia(listOf(current))
                    }
                    navigator.safeBack()
                }
            }
        }
    )

    Scaffold(
        topBar = {
            StickyTopBar(
                title = media?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.sticker),
                overflow = { close ->
                    StickyMenuItem(
                        text = stringResource(R.string.sticker_share),
                        icon = Icons.Filled.Share,
                        onClick = {
                            close()
                            media?.let { context.shareSticker(it.fileName) }
                        }
                    )
                    StickyMenuItem(
                        text = stringResource(if (packId > 0) R.string.pack_remove else R.string.delete),
                        icon = Icons.Filled.Delete,
                        onClick = {
                            close()
                            confirmDelete = true
                        }
                    )
                }
            )
        },
        bottomBar = {
            media?.let { current ->
                BottomActionBar(
                    primaryLabel = stringResource(R.string.sticker_edit),
                    onPrimary = {
                        if (animated) navigator.navigateTo(
                            GifEditorScreenDestination(
                                kind = GifSourceKind.ANIMATED.name,
                                uris = android.net.Uri.fromFile(context.resolveStickerImage(current.fileName)).toString(),
                                mediaId = current.id
                            )
                        ) else navigator.navigateTo(CreateNewStickerScreenDestination(mediaId = current.id))
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            media?.let { actualSticker ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val file = context.resolveStickerImage(actualSticker.fileName)
                    if (animated) AnimatedWebpImage(
                        file = file,
                        side = 384,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(24.dp)
                    ) else GlideImage(
                        model = file,
                        contentDescription = null,
                        transition = CrossFade,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(24.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoRow(
                            label = stringResource(R.string.sticker_name),
                            value = actualSticker.name.ifBlank { stringResource(R.string.sticker_unnamed) },
                            modifier = Modifier.clickable { renaming = true },
                            trailing = { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.sticker_rename_title), modifier = Modifier.padding(start = 8.dp)) }
                        )
                        InfoRow(
                            label = stringResource(R.string.sticker_size),
                            value = Formatter.formatShortFileSize(context, actualSticker.size)
                        )
                        InfoRow(label = stringResource(R.string.sticker_emojis), value = actualSticker.emojis.joinToString(" "))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = modifier.fillMaxWidth()
) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

