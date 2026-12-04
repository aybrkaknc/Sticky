package com.aybrkaknc.sticky.screens.sticker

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.STICKER_SIZE
import com.aybrkaknc.sticky.stickers.shareStickerBytes
import com.aybrkaknc.sticky.ui.components.StickerEmojiPicker
import com.aybrkaknc.sticky.ui.components.StickyButton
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
    packName: String,
    packStickerCount: Int,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onSaveAnother: () -> Unit
) {
    if (sheet == null) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        when (sheet) {
            EditorSheet.GRID -> GridSheet(vm, onDismiss)
            EditorSheet.EDITS -> EditsSheet(vm, onDismiss)
            EditorSheet.SAVE -> SaveSheet(vm, packName, packStickerCount, onSave, onSaveAnother, onDismiss)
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
    packName: String,
    packStickerCount: Int,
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
                    .background(
                        if (emoji != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                    .border(StickyKit.TileBorder, StickyKit.Ink)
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
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        CheckRow(true, stringResource(R.string.check_size, STICKER_SIZE, STICKER_SIZE))
        vm.previewInfo?.let {
            val kb = (it.webp.bytes.size + 999) / 1000
            CheckRow(
                ok = it.webp.bytes.size <= STICKER_MAX_BYTES,
                text = stringResource(R.string.check_file, kb),
                detail = stringResource(R.string.check_file_limit)
            )
            LinearProgressIndicator(
                progress = { (it.webp.bytes.size / STICKER_MAX_BYTES.toFloat()).coerceAtMost(1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        CheckRow(
            ok = vm.hasEmoji,
            text = stringResource(R.string.step_emoji),
            detail = "${vm.settings.emojis.size} / $MAX_EMOJIS"
        )
        CheckRow(
            ok = packStickerCount < MAX_PACK,
            text = stringResource(R.string.check_pack, packName),
            detail = stringResource(R.string.pack_count, packStickerCount + 1)
        )
    }

    StickyButton(
        text = stringResource(R.string.add_to_pack),
        enabled = vm.hasEmoji,
        onClick = onSave,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
    )
    StickyButton(
        text = stringResource(R.string.save_add_another),
        enabled = vm.hasEmoji,
        secondary = true,
        onClick = onSaveAnother,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
    )
    val context = LocalContext.current
    val bytes = vm.previewInfo?.webp?.bytes
    val saveCopy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/webp")) { uri ->
        if (uri != null && bytes != null) {
            val saved = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null }.getOrDefault(false)
            Toast.makeText(context, if (saved) R.string.copy_saved else R.string.error_save_failed, Toast.LENGTH_SHORT).show()
        }
    }
    StickyButton(
        text = stringResource(R.string.save_copy),
        enabled = bytes != null,
        secondary = true,
        onClick = { saveCopy.launch("sticker.webp") },
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
    )
    StickyButton(
        text = stringResource(R.string.share),
        enabled = bytes != null,
        secondary = true,
        onClick = { bytes?.let(context::shareStickerBytes) },
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
    )
}

private const val MAX_PACK = 30

@Composable
private fun CheckRow(ok: Boolean, text: String, detail: String? = null) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    Icon(
        imageVector = if (ok) Icons.Filled.Check else Icons.Filled.Info,
        contentDescription = null,
        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.size(20.dp)
    )
    Text(text = text, modifier = Modifier.weight(1f))
    if (detail != null) Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
