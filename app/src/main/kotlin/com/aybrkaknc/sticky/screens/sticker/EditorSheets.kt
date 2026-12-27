package com.aybrkaknc.sticky.screens.sticker

import java.util.Locale
import com.aybrkaknc.sticky.ui.components.StickyProgress
import com.aybrkaknc.sticky.ui.components.StickySheet
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.aybrkaknc.sticky.stickers.MAX_STICKER_NAME
import com.aybrkaknc.sticky.ui.components.StickyTextField
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.stickers.shareStickerBytes
import com.aybrkaknc.sticky.ui.components.StickerEmojiPicker
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType

enum class EditorSheet { GRID, EDITS, SAVE }

private const val MAX_EMOJIS = 3
private const val GRID_COLUMNS = 3

@Suppress("ViewModelForwarding", "LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheets(
    vm: StickerEditorViewModel,
    sheet: EditorSheet?,
    packStickerCount: Int?,
    editing: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onSaveAnother: () -> Unit
) {
    if (sheet == null) return
    StickySheet(onDismissRequest = onDismiss, fullHeight = true) {
        when (sheet) {
            EditorSheet.GRID -> GridSheet(vm, onDismiss)
            EditorSheet.EDITS -> EditsSheet(vm, onDismiss)
            EditorSheet.SAVE -> SaveSheet(vm, packStickerCount, editing, onSave, onSaveAnother, onDismiss)
        }
    }
}

/** Sheet title with a back arrow that closes the sheet. */
@Composable
private fun SheetBack(title: String, onBack: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
    }
    Text(text = title, style = StickyType.B2, modifier = Modifier.offset(x = (-12).dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridSheet(vm: StickerEditorViewModel, onDismiss: () -> Unit) = Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)
) {
    SheetBack(title = stringResource(R.string.tab_tools_title), onBack = onDismiss)
    Spacer(modifier = Modifier.height(12.dp))
    FlowRow(maxItemsInEachRow = GRID_COLUMNS, modifier = Modifier.fillMaxWidth()) {
        vm.tools.forEach { tool ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                ToolItem(vm = vm, tool = tool, afterClick = onDismiss)
            }
        }
    }
}

@Composable
private fun EditsSheet(vm: StickerEditorViewModel, onDismiss: () -> Unit) = Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)
) {
    val context = LocalContext.current
    val applied = vm.tools.filter { vm.isApplied(it) }

    SheetBack(title = stringResource(R.string.edits), onBack = onDismiss)
    Text(
        text = stringResource(if (applied.isEmpty()) R.string.edits_empty else R.string.edits_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
    )
    applied.forEach { tool ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    vm.openTool(tool)
                    onDismiss()
                }
                .padding(vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
            ) {
                Icon(painterResource(tool.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(tool.label), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = vm.summary(context, tool),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { vm.removeEdit(tool) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}

@Composable
private fun SaveSheet(
    vm: StickerEditorViewModel,
    packStickerCount: Int?,
    editing: Boolean,
    onSave: () -> Unit,
    onSaveAnother: () -> Unit,
    onDismiss: () -> Unit
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        vm.previewInfo?.let {
            Image(
                bitmap = it.bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            )
        }
        SheetBack(title = stringResource(R.string.tab_save_title), onBack = onDismiss)
    }
    Spacer(modifier = Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        for (index in 0 until MAX_EMOJIS) {
            val emoji = vm.settings.emojis.getOrNull(index)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(StickyKit.Shape)
                    .background(
                        if (emoji != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                    .border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape)
                    .clickable(enabled = emoji != null) {
                        vm.change { settings -> settings.copy(emojis = settings.emojis.filterIndexed { i, _ -> i != index }) }
                    }
            ) {
                Text(text = emoji ?: "+", fontSize = 26.sp)
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    StickerEmojiPicker(onPicked = { picked ->
        if (vm.settings.emojis.size < MAX_EMOJIS && picked !in vm.settings.emojis) {
            vm.change { it.copy(emojis = it.emojis + picked) }
        }
    })
    Spacer(modifier = Modifier.height(12.dp))
    if (!editing) {
        StickyTextField(
            label = stringResource(R.string.sticker_name_optional),
            value = vm.name,
            onValueChange = { vm.name = it },
            maxLength = MAX_STICKER_NAME,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            CheckChip(true, stringResource(R.string.check_size, STICKER_SIZE, STICKER_SIZE), Modifier.weight(1f))
            val info = vm.previewInfo
            CheckChip(
                ok = info != null && info.webp.bytes.size <= STICKER_MAX_BYTES,
                text = "${((info?.webp?.bytes?.size ?: 0) + 999) / 1000} / ${STICKER_MAX_BYTES / 1000} KB",
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            CheckChip(
                ok = vm.hasEmoji,
                text = stringResource(R.string.step_emoji) + " ${vm.settings.emojis.size} / $MAX_EMOJIS",
                modifier = Modifier.weight(1f)
            )
            if (packStickerCount != null) CheckChip(
                ok = packStickerCount < MAX_PACK,
                text = stringResource(R.string.pack_count, packStickerCount + 1),
                modifier = Modifier.weight(1f)
            )
        }
        vm.previewInfo?.let {
            StickyProgress(
                progress = { (it.webp.bytes.size / STICKER_MAX_BYTES.toFloat()).coerceAtMost(1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    val context = LocalContext.current
    val bytes = vm.previewInfo?.webp?.bytes
    val saveCopy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/webp")) { uri ->
        if (uri != null && bytes != null) {
            val saved = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null }.getOrDefault(false)
            Toast.makeText(context, if (saved) R.string.copy_saved else R.string.error_save_failed, Toast.LENGTH_SHORT).show()
        }
    }
    val save = stringResource(
        when {
            editing -> R.string.save_changes
            packStickerCount != null -> R.string.add_to_pack
            else -> R.string.save_to_library
        }
    )
    // Two columns. While editing there is no "make another", so the main action takes a whole row.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(Icons.Filled.Check, save, vm.hasEmoji, onSave, Modifier.weight(1f), primary = true)
            if (!editing) ActionTile(
                Icons.Filled.Add, stringResource(R.string.save_add_another), vm.hasEmoji, onSaveAnother, Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ActionTile(
                Icons.Filled.KeyboardArrowDown, stringResource(R.string.save_copy), bytes != null,
                { saveCopy.launch("sticker.webp") }, Modifier.weight(1f)
            )
            ActionTile(
                Icons.Filled.Share, stringResource(R.string.share), bytes != null,
                { bytes?.let(context::shareStickerBytes) }, Modifier.weight(1f)
            )
        }
    }
}

/** A save action as a tile: icon above a label that may take two lines. */
@Composable
private fun ActionTile(
    icon: ImageVector,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    val fill = if (primary) StickyKit.Amber else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (primary) Color.Black else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(64.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(StickyKit.Shape)
            .background(fill)
            .border(StickyKit.Border, StickyKit.ink, StickyKit.Shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(
            text = text.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

private const val MAX_PACK = 30

@Composable
private fun CheckChip(ok: Boolean, text: String, modifier: Modifier = Modifier) {
    val tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(StickyKit.Shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, tint, StickyKit.Shape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Filled.Check else Icons.Filled.Info,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(text = text, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}
