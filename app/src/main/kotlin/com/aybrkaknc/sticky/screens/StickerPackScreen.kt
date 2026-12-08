package com.aybrkaknc.sticky.screens

import java.util.Locale
import com.bumptech.glide.integration.compose.CrossFade
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.ui.draw.drawBehind
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.destinations.EditPackScreenDestination
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.destinations.StickerScreenDestination
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.MAX_PACK_STICKERS
import com.aybrkaknc.sticky.destinations.PackPickerScreenDestination
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.aybrkaknc.sticky.stickers.shareSticker
import com.aybrkaknc.sticky.stickers.whatsapp.addToWhatsapp
import com.aybrkaknc.sticky.ui.components.AppBarAction
import com.aybrkaknc.sticky.ui.components.StickyMenuItem
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.DialogButton
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.NavigationAwareBack
import com.aybrkaknc.sticky.ui.components.StickyCard
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.findActivity
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.safeBack
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph

private const val MAX_STICKERS = MAX_PACK_STICKERS
private const val MIN_STICKERS = 3

private val WhatsappGreen = Color(0xFF25D366)

private enum class DeleteTarget { SELECTION, PACK }

@Suppress("LongMethod")
@OptIn(ExperimentalGlideComposeApi::class, ExperimentalFoundationApi::class)
@Destination<RootGraph>
@Composable
fun StickerPackScreen(packId: Long) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    val pack by Database.pack(packId).collectAsState(initial = null)

    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }
    var menuSticker by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()

    var showSizeInfo by remember { mutableStateOf(false) }

    fun clearSelection() {
        selected.clear()
        selecting = false
    }

    BackHandler(enabled = selecting) { clearSelection() }

    pack?.let { actualPack ->
        deleteTarget?.let { target ->
            val selection = target == DeleteTarget.SELECTION
            ConfirmationDialog(
                title = stringResource(if (selection) R.string.pack_remove_short else R.string.delete_confirmation_title),
                question = if (selection) stringResource(R.string.pack_remove_question, selected.size)
                else stringResource(R.string.delete_all_confirmation_description),
                confirmButton = stringResource(if (selection) R.string.pack_remove_short else R.string.delete),
                icon = Icons.Filled.Delete,
                danger = true,
                onDismiss = { confirmed ->
                    deleteTarget = null
                    if (confirmed) with(context) {
                        if (selection) {
                            val chosen = actualPack.stickers.filter { it.id in selected }
                            clearSelection()
                            scope.launch { StickerRepository.removeFromPack(chosen) }
                        } else {
                            StickerRepository.deletePack(actualPack)
                            navigator.safeBack()
                        }
                    }
                }
            )
        }

        val addToWhatsapp = {
            if (actualPack.stickers.size !in (MIN_STICKERS..MAX_STICKERS)) showSizeInfo = true
            else context.findActivity()?.apply { actualPack.pack.addToWhatsapp() }
            Unit
        }

        if (showSizeInfo) StickyDialog(
            onDismissRequest = { showSizeInfo = false },
            title = stringResource(R.string.pack_size_dialog_title),
            badge = Icons.Filled.Info,
            text = {
                Text(text = stringResource(R.string.pack_size_dialog_body, MIN_STICKERS, MAX_STICKERS, actualPack.stickers.size))
            },
            confirmButton = { DialogButton(text = stringResource(R.string.ok_button), onClick = { showSizeInfo = false }) }
        )

        Scaffold(
            topBar = {
                if (selecting) StickyTopBar(
                    title = stringResource(R.string.format_selected_count, selected.size),
                    navigationIcon = {
                        AppBarAction(
                            icon = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.back),
                            onClick = ::clearSelection
                        )
                    },
                    actions = {
                        AppBarAction(
                            icon = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.pack_remove),
                            onClick = { deleteTarget = DeleteTarget.SELECTION }
                        )
                    }
                ) else StickyTopBar(
                    title = actualPack.pack.name.uppercase(Locale.getDefault()),
                    sticker = true,
                    ripple = true,
                    navigationIcon = { NavigationAwareBack() },
                    overflow = { close ->
                        StickyMenuItem(
                            text = stringResource(R.string.sticker_edit),
                            icon = Icons.Filled.Edit,
                            onClick = {
                                close()
                                navigator.navigateTo(EditPackScreenDestination(packId = packId))
                            }
                        )
                        if (actualPack.stickers.isNotEmpty()) StickyMenuItem(
                            text = stringResource(R.string.sticker_select),
                            icon = Icons.Filled.CheckCircle,
                            onClick = {
                                close()
                                selecting = true
                            }
                        )
                        StickyMenuItem(
                            text = stringResource(R.string.delete),
                            icon = Icons.Filled.Delete,
                            onClick = {
                                close()
                                deleteTarget = DeleteTarget.PACK
                            }
                        )
                    }
                )
            },
            bottomBar = {
                Column {
                    if (!selecting) Text(
                        text = stringResource(R.string.pack_count_label, actualPack.stickers.size, MAX_STICKERS),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    when {
                        selecting -> BottomActionBar(
                            primaryLabel = stringResource(R.string.pack_remove),
                            onPrimary = { deleteTarget = DeleteTarget.SELECTION }
                        )
                        actualPack.stickers.size < MAX_STICKERS -> BottomActionBar(
                            primaryLabel = stringResource(R.string.picker_title),
                            onPrimary = { navigator.navigateTo(PackPickerScreenDestination(packId = packId)) },
                            extraLabel = if (actualPack.stickers.isEmpty()) null else stringResource(R.string.pack_add_to_whatsapp),
                            onExtra = addToWhatsapp,
                            extraColor = WhatsappGreen
                        )
                        else -> BottomActionBar(
                            primaryLabel = stringResource(R.string.pack_add_to_whatsapp),
                            onPrimary = addToWhatsapp,
                            primaryColor = WhatsappGreen
                        )
                    }
                }
            }
        ) { paddingValues ->
            if (actualPack.stickers.isEmpty()) PackEmpty(Modifier.fillMaxSize().padding(paddingValues)) else LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(actualPack.stickers, key = { it.id }) {
                    StickyCard(
                        onClick = {
                            if (selecting) {
                                if (it.id in selected) selected -= it.id else selected += it.id
                                if (selected.isEmpty()) selecting = false
                            } else
                                navigator.navigateTo(StickerScreenDestination(mediaId = it.mediaId, packId = packId))
                        },
                        onLongClick = { menuSticker = it.id },
                        modifier = Modifier.animateItem().fillMaxWidth().aspectRatio(1f),
                        contentModifier = Modifier.fillMaxSize(),
                        borderWidth = 2.dp,
                        fill = Color.Black
                    ) {
                        if (actualPack.pack.animatedStickerPack) AnimatedWebpImage(
                            file = context.resolveStickerImage(it.imageFileName),
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        ) else GlideImage(
                            model = context.resolveStickerImage(it.imageFileName),
                            contentDescription = null,
                            transition = CrossFade,
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                        if (it.id in selected) Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                        StickyDropdownMenu(expanded = menuSticker == it.id, onDismissRequest = { menuSticker = null }) {
                            StickyMenuItem(
                                text = stringResource(R.string.sticker_select),
                                icon = Icons.Filled.CheckCircle,
                                onClick = {
                                    menuSticker = null
                                    selecting = true
                                    selected += it.id
                                }
                            )
                            StickyMenuItem(
                                text = stringResource(R.string.sticker_share),
                                icon = Icons.Filled.Share,
                                onClick = {
                                    menuSticker = null
                                    scope.launch {
                                        val original = withContext(Dispatchers.IO) { Database.mediaBlocking(it.mediaId)?.fileName }
                                        context.shareSticker(original ?: it.imageFileName)
                                    }
                                }
                            )
                            StickyMenuItem(
                                text = stringResource(R.string.sticker_edit),
                                icon = Icons.Filled.Edit,
                                onClick = {
                                    menuSticker = null
                                    scope.launch {
                                        val media = withContext(Dispatchers.IO) { Database.mediaBlocking(it.mediaId) } ?: return@launch
                                        if (media.animated) navigator.navigateTo(
                                            GifEditorScreenDestination(
                                                kind = GifSourceKind.ANIMATED.name,
                                                uris = android.net.Uri.fromFile(context.resolveStickerImage(media.fileName)).toString(),
                                                mediaId = media.id
                                            )
                                        ) else navigator.navigateTo(CreateNewStickerScreenDestination(mediaId = media.id))
                                    }
                                }
                            )
                            StickyMenuItem(
                                text = stringResource(R.string.pack_remove),
                                icon = Icons.Filled.Delete,
                                onClick = {
                                    menuSticker = null
                                    selected.clear()
                                    selected += it.id
                                    deleteTarget = DeleteTarget.SELECTION
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackEmpty(modifier: Modifier = Modifier) = androidx.compose.foundation.layout.Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .padding(32.dp)
            .dashedBorder(StickyKit.Border, StickyKit.ink)
            .padding(24.dp)
    ) {
        Text(text = stringResource(R.string.pack_empty_title), style = StickyType.B3)
        Text(
            text = stringResource(R.string.pack_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

private fun Modifier.dashedBorder(width: androidx.compose.ui.unit.Dp, color: androidx.compose.ui.graphics.Color) = drawBehind {
    val w = width.toPx()
    drawRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = w,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 2))
        )
    )
}
