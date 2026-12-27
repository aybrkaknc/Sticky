@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi::class
)

package com.aybrkaknc.sticky.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.MAX_PACK_STICKERS
import com.aybrkaknc.sticky.ui.components.DialogButton
import com.aybrkaknc.sticky.ui.components.StickerTitle
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.StickySheet
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.ui.components.TrayIcon
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.bumptech.glide.integration.compose.GlideImage

private const val PREVIEWS = 3
private const val MAX_NAME = 128

/** Chooses the packs the selected library pictures go into; several packs can be picked at once. */
@Composable
fun ChoosePackSheet(
    media: List<Media>,
    packs: List<StickerPackWithStickers>,
    onDismiss: () -> Unit,
    onAdd: (packIds: List<Long>) -> Unit,
    onNewPack: (name: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val chosen = remember { mutableStateListOf<Long>() }
    var naming by remember { mutableStateOf(false) }

    if (naming) {
        var name by remember { mutableStateOf("") }
        val create = { if (name.isNotBlank()) onNewPack(name.trim()) }
        StickyDialog(
            onDismissRequest = { naming = false },
            title = stringResource(R.string.new_pack),
            badge = Icons.Filled.Add,
            text = {
                StickyTextField(
                    label = stringResource(R.string.name),
                    value = name,
                    onValueChange = { name = it },
                    maxLength = MAX_NAME,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                    onImeAction = { create() }
                )
            },
            confirmButton = { DialogButton(text = stringResource(R.string.save), enabled = name.isNotBlank(), onClick = { create() }) },
            dismissButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { naming = false }) }
        )
    }

    StickySheet(onDismissRequest = onDismiss, modifier = modifier, fullHeight = true) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp)
        ) {
            StickerTitle(title = stringResource(R.string.pick_pack_title), style = StickyType.B2, strokeWidth = 5.dp, shadowOffset = 3.dp)
            SelectedPictures(media)
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(StickyKit.Shape)
                    .border(StickyKit.TileBorder, MaterialTheme.colorScheme.outline, StickyKit.Shape)
                    .clickable { naming = true }
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(text = stringResource(R.string.pick_pack_new), style = MaterialTheme.typography.labelLarge)
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                items(packs, key = { it.pack.id }) { pack ->
                    PackRow(
                        pack = pack,
                        media = media,
                        chosen = pack.pack.id in chosen,
                        onToggle = { if (pack.pack.id in chosen) chosen -= pack.pack.id else chosen += pack.pack.id }
                    )
                }
            }
            StickyButton(
                text = stringResource(R.string.pick_pack_confirm, chosen.size),
                enabled = chosen.isNotEmpty(),
                onClick = { onAdd(chosen.toList()) },
                modifier = Modifier.fillMaxWidth().alpha(if (chosen.isEmpty()) 0.5f else 1f)
            )
        }
    }
}

@Composable
private fun SelectedPictures(media: List<Media>) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        media.forEach {
            GlideImage(
                model = context.resolveStickerImage(it.fileName),
                contentDescription = it.name.ifBlank { null },
                modifier = Modifier.size(40.dp).clip(StickyKit.Shape).background(Color.Black).border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape).padding(3.dp)
            )
        }
        Text(
            text = stringResource(R.string.pick_pack_selected, media.size, media.count { it.animated }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PackRow(pack: StickerPackWithStickers, media: List<Media>, chosen: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val held = pack.stickers.map { it.mediaId }.toSet()
    val fresh = media.filter { it.id !in held }
    val size = pack.stickers.size
    val adding = minOf(fresh.size, MAX_PACK_STICKERS - size)

    val info = buildList {
        add(if (chosen) "$size / $MAX_PACK_STICKERS → ${size + adding} / $MAX_PACK_STICKERS" else "$size / $MAX_PACK_STICKERS")
        when {
            size >= MAX_PACK_STICKERS -> add(stringResource(R.string.pick_pack_full))
            fresh.isEmpty() -> add(stringResource(R.string.pick_pack_all_there))
            else -> {
                if (fresh.size < media.size) add(stringResource(R.string.pick_pack_some_there, media.size - fresh.size))
                // A pack that turns animated may have to be added to WhatsApp again.
                if (size > 0 && !pack.pack.animatedStickerPack && fresh.any { it.animated }) {
                    add(stringResource(R.string.pick_pack_turns_animated))
                }
            }
        }
    }.joinToString(" · ")

    StickyCard(
        onClick = { if (adding > 0) onToggle() },
        modifier = Modifier.alpha(if (adding > 0) 1f else 0.5f),
        contentModifier = Modifier.fillMaxWidth(),
        borderWidth = StickyKit.TileBorder,
        fill = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            TrayIcon(model = context.resolveStickerImage(pack.pack.trayImageFile), size = 40.dp, modifier = Modifier.rotate(-6f))
            Column(Modifier.weight(1f)) {
                Text(text = pack.pack.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                pack.stickers.take(PREVIEWS).forEach {
                    GlideImage(
                        model = context.resolveStickerImage(it.imageFileName),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp).clip(StickyKit.SmallShape).background(Color.Black).border(1.dp, StickyKit.ink, StickyKit.SmallShape).padding(2.dp)
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(StickyKit.SmallShape)
                    .background(if (chosen) StickyKit.Amber else Color.Transparent)
                    .border(StickyKit.TileBorder, MaterialTheme.colorScheme.outline, StickyKit.SmallShape)
            ) {
                if (chosen) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            }
        }
    }
}
