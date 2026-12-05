package com.aybrkaknc.sticky.screens

import com.aybrkaknc.sticky.ui.components.DialogButton
import androidx.compose.material.icons.filled.Share
import com.aybrkaknc.sticky.ui.components.StickyIconButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextAlign
import com.aybrkaknc.sticky.preferences.PackPreferences
import com.aybrkaknc.sticky.ui.components.StickyButton
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.Column
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.CreateNewPackScreenDestination
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.destinations.EditPackScreenDestination
import com.aybrkaknc.sticky.destinations.SettingsScreenDestination
import com.aybrkaknc.sticky.destinations.StickerPackScreenDestination
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.ui.components.AppBarAction
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.PackCard
import com.aybrkaknc.sticky.ui.components.StickyMenuItem
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.ANIMATED_MAX_MS
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.videoDurationMs
import com.aybrkaknc.sticky.screens.gif.VideoLinkFlow
import com.aybrkaknc.sticky.util.IncomingImages
import com.aybrkaknc.sticky.util.navigateTo
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val everyPack by StickerRepository.packs.collectAsState()
    val stickerPacks = everyPack.filter { !it.pack.animatedStickerPack }
    val pagerState = rememberPagerState(initialPage = if (PackPreferences.gifTab) 1 else 0, pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val gifPage = pagerState.currentPage == 1

    LaunchedEffect(pagerState.settledPage) { PackPreferences.gifTab = pagerState.settledPage == 1 }

    var menuPack by remember { mutableStateOf<Long?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    var confirmDelete by remember { mutableStateOf(false) }

    fun clearSelection() {
        selected.clear()
        selecting = false
    }

    fun toggle(id: Long) {
        if (id in selected) selected -= id else selected += id
        if (selected.isEmpty()) selecting = false
    }

    BackHandler(enabled = selecting) { clearSelection() }

    if (confirmDelete) ConfirmationDialog(
        title = stringResource(R.string.delete_confirmation_title),
        question = stringResource(R.string.packs_delete_question, selected.size),
        confirmButton = stringResource(R.string.delete),
        icon = Icons.Filled.Delete,
        danger = true,
        onDismiss = { confirmed ->
            confirmDelete = false
            if (confirmed) {
                val doomed = everyPack.filter { it.pack.id in selected }
                clearSelection()
                with(context) { doomed.forEach { StickerRepository.deletePack(it) } }
            }
        }
    )

    var linkTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    linkTarget?.let { (packId, url) ->
        VideoLinkFlow(packId, url, 0, onDismiss = { linkTarget = null }, onDone = { linkTarget = null })
    }

    if (IncomingImages.uris.isNotEmpty() || IncomingImages.link != null) {
        val kind = IncomingImages.animatedKind
        val sharedLink = IncomingImages.link
        val targets = if (kind != null || sharedLink != null) everyPack.filter { it.pack.animatedStickerPack } else stickerPacks
        StickyDialog(
            onDismissRequest = IncomingImages::dismiss,
            title = stringResource(R.string.share_pick_pack),
            badge = Icons.Filled.Share,
            text = {
                if (targets.isEmpty()) Text(text = stringResource(if (kind != null || sharedLink != null) R.string.share_no_gif_pack else R.string.share_no_pack))
                else Column {
                    targets.forEach { entry ->
                        StickyTextButton(onClick = {
                            if (sharedLink != null) {
                                linkTarget = entry.pack.id to sharedLink
                                IncomingImages.dismiss()
                            } else if (kind != null) {
                                val uri = IncomingImages.take().first()
                                val end = if (kind == GifSourceKind.VIDEO) {
                                    minOf(videoDurationMs(context, uri), ANIMATED_MAX_MS.toLong())
                                } else 0L
                                navigator.navigateTo(
                                    GifEditorScreenDestination(
                                        packId = entry.pack.id,
                                        kind = kind.name,
                                        uris = uri.toString(),
                                        endMs = end
                                    )
                                )
                            } else navigator.navigateTo(CreateNewStickerScreenDestination(packId = entry.pack.id))
                        }) { Text(text = entry.pack.name) }
                    }
                }
            },
            confirmButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = IncomingImages::dismiss) }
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
                        onClick = { confirmDelete = true }
                    )
                }
            ) else StickyTopBar(
                title = stringResource(R.string.app_label).lowercase(),
                sticker = true,
                badge = true,
                ripple = true,
                titleGap = 0.dp,
                navigationIcon = {},
                actions = {
                    StickyIconButton(
                        onClick = { navigator.navigateTo(SettingsScreenDestination) },
                        icon = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings) // for testing
                    )
                }
            )
        },
        bottomBar = {
            if (selecting) BottomActionBar(
                primaryLabel = stringResource(R.string.delete),
                onPrimary = { confirmDelete = true }
            ) else BottomActionBar(
                primaryLabel = stringResource(if (gifPage) R.string.gif_new_pack else R.string.new_pack),
                onPrimary = { navigator.navigateTo(CreateNewPackScreenDestination(animated = gifPage)) },
                primaryModifier = Modifier.testTag("homeFab")
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (!selecting) Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                StickyButton(
                    text = stringResource(R.string.tab_sticker),
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    secondary = gifPage,
                    modifier = Modifier.weight(1f)
                )
                StickyButton(
                    text = stringResource(R.string.tab_gif),
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    secondary = !gifPage,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !selecting,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { page ->
                val pagePacks = everyPack.filter { it.pack.animatedStickerPack == (page == 1) }
                Box(modifier = Modifier.fillMaxSize()) {
                    if (pagePacks.isEmpty()) {
                        if (page == 1) GifEmpty(modifier = Modifier.align(Alignment.Center)) else StickerEmpty(
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(pagePacks, key = { it.pack.id }) {
                            Box(modifier = Modifier.animateItem()) {
                                PackCard(
                                    pack = it,
                                    selected = it.pack.id in selected,
                                    onClick = {
                                        if (selecting) toggle(it.pack.id)
                                        else navigator.navigateTo(StickerPackScreenDestination(packId = it.pack.id))
                                    },
                                    onLongClick = { menuPack = it.pack.id }
                                )
                                StickyDropdownMenu(expanded = menuPack == it.pack.id, onDismissRequest = { menuPack = null }) {
                                    StickyMenuItem(
                                        text = stringResource(R.string.sticker_edit),
                                        icon = Icons.Filled.Edit,
                                        onClick = {
                                            menuPack = null
                                            navigator.navigateTo(EditPackScreenDestination(packId = it.pack.id))
                                        }
                                    )
                                    StickyMenuItem(
                                        text = stringResource(R.string.sticker_select),
                                        icon = Icons.Filled.CheckCircle,
                                        onClick = {
                                            menuPack = null
                                            selecting = true
                                            if (it.pack.id !in selected) selected += it.pack.id
                                        }
                                    )
                                    StickyMenuItem(
                                        text = stringResource(R.string.delete),
                                        icon = Icons.Filled.Delete,
                                        onClick = {
                                            menuPack = null
                                            selected.clear()
                                            selected += it.pack.id
                                            confirmDelete = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerEmpty(modifier: Modifier = Modifier) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.padding(32.dp)
) {
    Icon(
        imageVector = Icons.Filled.Add,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(48.dp)
    )
    Text(
        text = stringResource(R.string.home_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun GifEmpty(modifier: Modifier = Modifier) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = modifier.padding(32.dp)
) {
    Text(text = stringResource(R.string.gif_empty_title), style = MaterialTheme.typography.titleMedium)
    Text(
        text = stringResource(R.string.gif_empty_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}
