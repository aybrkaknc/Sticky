@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens.gif

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.MAX_STICKER_NAME
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.animated.AnimatedFile
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.analyzeAnimated
import com.aybrkaknc.sticky.stickers.animated.encodeAnimatedWebp
import com.aybrkaknc.sticky.stickers.animated.loadAnimated
import com.aybrkaknc.sticky.ui.components.DialogButton
import com.aybrkaknc.sticky.ui.components.EmojiChooser
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.StickyProgress
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.bumptech.glide.integration.compose.GlideImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val MAX_EMOJIS = 3
private const val CHECK_DIALOG_DELAY_MS = 300L
private val PREVIEW_SIZE = 160.dp

private enum class ReadyStage { Checking, Ask, Emoji }

/** A GIF fitted to a sticker without the editor; null when it cannot be made to fit in 500 KB. */
private suspend fun convertGif(context: android.content.Context, file: File): ByteArray? = withContext(Dispatchers.Default) {
    val clip = loadAnimated(context, Uri.fromFile(file)) ?: return@withContext null
    val dir = File(context.cacheDir, "gif_render/${UUID.randomUUID()}")
    try {
        val frames = RenderedFrames.create(clip.store, GifEdit(clip.frames), dir)
        try {
            encodeAnimatedWebp(frames)?.bytes
        } finally {
            frames.release()
        }
    } finally {
        clip.store.clear()
    }
}

/**
 * Checks an incoming animated picture. When it already fits WhatsApp's limits, offers to save it as it is
 * or to edit it; otherwise it calls [onEdit] straight away. [onStill] runs for a still or unreadable
 * file (by default the same as [onEdit]). [onFinish] runs when the flow ends without opening the editor,
 * with true when a sticker was saved.
 */
@Suppress("MultipleEmitters")
@Composable
fun ReadyAnimatedFlow(
    uri: Uri,
    packId: Long,
    onEdit: () -> Unit,
    onFinish: (saved: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onStill: () -> Unit = onEdit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentEdit by rememberUpdatedState(onEdit)
    val currentFinish by rememberUpdatedState(onFinish)
    val currentStill by rememberUpdatedState(onStill)
    var stage by remember(uri) { mutableStateOf(ReadyStage.Checking) }
    var found by remember(uri) { mutableStateOf<AnimatedFile?>(null) }
    var slow by remember(uri) { mutableStateOf(false) }
    var emojis by remember(uri) { mutableStateOf<List<String>>(emptyList()) }
    var name by remember(uri) { mutableStateOf("") }
    var busy by remember(uri) { mutableStateOf(false) }
    var turnsAnimated by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri) {
        val checked = analyzeAnimated(context, uri)
        when {
            checked == null -> currentStill()
            !checked.ready -> currentEdit()
            else -> {
                found = checked
                stage = ReadyStage.Ask
            }
        }
    }
    LaunchedEffect(uri) {
        delay(CHECK_DIALOG_DELAY_MS)
        slow = true
    }
    LaunchedEffect(packId) {
        if (packId > 0) turnsAnimated = withContext(Dispatchers.IO) {
            Database.getPacksBlocking().firstOrNull { it.pack.id == packId }
                ?.let { !it.pack.animatedStickerPack && it.stickers.isNotEmpty() } == true
        }
    }

    val ready = found
    if (stage == ReadyStage.Checking && slow) StickyDialog(
        onDismissRequest = {},
        modifier = modifier,
        title = stringResource(R.string.ready_checking),
        badge = Icons.Filled.Refresh,
        text = { StickyProgress(modifier = Modifier.fillMaxWidth()) },
        confirmButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { onFinish(false) }) }
    )

    if (stage == ReadyStage.Ask && ready != null) StickyDialog(
        onDismissRequest = { onFinish(false) },
        modifier = modifier,
        title = stringResource(R.string.ready_title),
        badge = Icons.Filled.CheckCircle,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(PREVIEW_SIZE).align(Alignment.CenterHorizontally).background(Color.Black)
                ) {
                    if (ready.fromGif) GlideImage(
                        model = ready.file,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(PREVIEW_SIZE)
                    ) else AnimatedWebpImage(ready.file, side = PREVIEW_SIZE.value.toInt() * 2, modifier = Modifier.size(PREVIEW_SIZE))
                }
                Text(text = stringResource(if (ready.fromGif) R.string.ready_body_gif else R.string.ready_body))
            }
        },
        dismissButton = { DialogButton(text = stringResource(R.string.sticker_edit), secondary = true, onClick = { onEdit() }) },
        confirmButton = { DialogButton(text = stringResource(R.string.save), onClick = { stage = ReadyStage.Emoji }) }
    )

    if (stage == ReadyStage.Emoji && ready != null) StickySheet(onDismissRequest = { onFinish(false) }, fullHeight = true) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)
        ) {
            Text(text = stringResource(R.string.tab_save_title), style = MaterialTheme.typography.titleMedium)
            EmojiChooser(emojis = emojis, onChange = { emojis = it }, max = MAX_EMOJIS)
            StickyTextField(
                label = stringResource(R.string.sticker_name_optional),
                value = name,
                onValueChange = { name = it },
                maxLength = MAX_STICKER_NAME,
                modifier = Modifier.fillMaxWidth()
            )
            if (packId > 0 && turnsAnimated) Text(
                text = stringResource(R.string.ready_pack_turns_animated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StickyButton(
                text = stringResource(if (packId > 0) R.string.add_to_pack else R.string.save_to_library),
                enabled = emojis.isNotEmpty() && !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        val bytes = if (ready.fromGif) convertGif(context, ready.file) else ready.file.readBytes()
                        if (bytes == null) {
                            busy = false
                            Toast.makeText(context, R.string.ready_convert_failed, Toast.LENGTH_LONG).show()
                            currentEdit()
                            return@launch
                        }
                        val media = with(context) { StickerRepository.insertAnimatedSticker(bytes, emojis, name.trim()) }
                        val added = if (media != null && packId > 0) with(context) { StickerRepository.addToPack(packId, listOf(media.id)) } else 0
                        busy = false
                        val message = when {
                            media == null -> R.string.error_save_failed
                            packId > 0 && added == 0 -> R.string.ready_pack_full
                            else -> R.string.ready_saved
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        currentFinish(media != null)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
