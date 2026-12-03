package com.aybrkaknc.sticky.screens

import android.text.format.Formatter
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.destinations.EditPackScreenDestination
import com.aybrkaknc.sticky.destinations.StickerScreenDestination
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.shareSticker
import com.aybrkaknc.sticky.stickers.whatsapp.addToWhatsapp
import com.aybrkaknc.sticky.ui.components.AppBarAction
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.NavigationAwareBack
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.findActivity
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.safeBack
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import kotlinx.coroutines.launch

private const val MAX_STICKERS = 30
private const val MIN_STICKERS = 3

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

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun clearSelection() {
        selected.clear()
        selecting = false
    }

    BackHandler(enabled = selecting) { clearSelection() }

    pack?.let { actualPack ->
        deleteTarget?.let { target ->
            ConfirmationDialog(
                title = stringResource(R.string.delete_confirmation_title),
                question = if (target == DeleteTarget.SELECTION) pluralStringResource(
                    id = R.plurals.delete_confirmation_description,
                    count = selected.size
                ) else stringResource(R.string.delete_all_confirmation_description),
                confirmButton = stringResource(R.string.delete),
                icon = { Icon(imageVector = Icons.Filled.Delete, contentDescription = null) },
                onDismiss = { confirmed ->
                    deleteTarget = null
                    if (confirmed) with(context) {
                        if (target == DeleteTarget.SELECTION) {
                            val selectedStickers = actualPack.stickers.filter { it.id in selected }
                            clearSelection()
                            selectedStickers.forEach { StickerRepository.deleteSticker(it) }
                        } else {
                            StickerRepository.deletePack(actualPack)
                            navigator.safeBack()
                        }
                    }
                }
            )
        }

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
                            contentDescription = stringResource(R.string.delete),
                            onClick = { deleteTarget = DeleteTarget.SELECTION }
                        )
                    }
                ) else StickyTopBar(
                    title = actualPack.pack.name,
                    navigationIcon = { NavigationAwareBack() },
                    actions = {
                        if (actualPack.stickers.isNotEmpty()) AppBarAction(
                            onClick = {
                                if (actualPack.stickers.size !in (MIN_STICKERS..MAX_STICKERS))
                                    return@AppBarAction coroutineScope.launch {
                                        snackbarHostState
                                            .showSnackbar(context.getString(R.string.error_pack_out_of_bounds))
                                    }.let {}
                                context.findActivity()?.apply {
                                    actualPack.pack.addToWhatsapp()
                                }
                            },
                            painter = painterResource(id = R.drawable.upload),
                            contentDescription = stringResource(R.string.pack_add_to_whatsapp)
                        )
                    },
                    overflow = { close ->
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.pack_edit_menu)) },
                            onClick = {
                                close()
                                navigator.navigateTo(EditPackScreenDestination(packId = packId))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.pack_delete_menu)) },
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
                    if (selecting) BottomActionBar(
                        primaryLabel = stringResource(R.string.delete),
                        onPrimary = { deleteTarget = DeleteTarget.SELECTION }
                    ) else if (actualPack.stickers.size < MAX_STICKERS) BottomActionBar(
                        primaryLabel = stringResource(R.string.new_sticker),
                        onPrimary = {
                            navigator.navigateTo(CreateNewStickerScreenDestination(packId = actualPack.pack.id))
                        },
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { paddingValues ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                GlideImage(
                                    model = context.resolveStickerImage(actualPack.pack.trayImageFile),
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Column {
                                    Text(text = actualPack.pack.publisher, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = Formatter.formatShortFileSize(context, actualPack.totalSize),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                items(actualPack.stickers, key = { it.id }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .combinedClickable(
                                onLongClick = { menuSticker = it.id },
                                onClick = {
                                    if (selecting) {
                                        if (it.id in selected) selected -= it.id else selected += it.id
                                        if (selected.isEmpty()) selecting = false
                                    } else
                                        navigator.navigateTo(StickerScreenDestination(stickerId = it.id))
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        GlideImage(
                            model = context.resolveStickerImage(it.imageFileName),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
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
                        DropdownMenu(expanded = menuSticker == it.id, onDismissRequest = { menuSticker = null }) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.sticker_select)) },
                                onClick = {
                                    menuSticker = null
                                    selecting = true
                                    selected += it.id
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.sticker_share)) },
                                onClick = {
                                    menuSticker = null
                                    context.shareSticker(it.imageFileName)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.sticker_edit)) },
                                onClick = {
                                    menuSticker = null
                                    navigator.navigateTo(
                                        CreateNewStickerScreenDestination(
                                            packId = actualPack.pack.id,
                                            sourceFile = it.imageFileName
                                        )
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.delete)) },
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
