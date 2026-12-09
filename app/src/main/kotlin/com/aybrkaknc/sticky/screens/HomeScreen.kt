package com.aybrkaknc.sticky.screens

import com.aybrkaknc.sticky.stickers.render
import com.aybrkaknc.sticky.stickers.PresetIcon
import android.widget.Toast
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.destinations.PackPickerScreenDestination
import com.aybrkaknc.sticky.destinations.StickerScreenDestination
import com.aybrkaknc.sticky.screens.gif.GifSourceSheet
import com.aybrkaknc.sticky.screens.sticker.StickerSourceSheet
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
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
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
import com.aybrkaknc.sticky.screens.gif.ReadyAnimatedFlow
import com.aybrkaknc.sticky.screens.gif.VideoLinkFlow
import android.net.Uri
import com.aybrkaknc.sticky.util.IncomingImages
import com.aybrkaknc.sticky.util.navigateTo
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val everyPack by StickerRepository.packs.collectAsState()
    val library by remember { Database.library() }.collectAsState(initial = emptyList())
    val pagerState = rememberPagerState(initialPage = PackPreferences.homeTab.coerceIn(0, PACKS_PAGE), pageCount = { PACKS_PAGE + 1 })
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage

    LaunchedEffect(pagerState.settledPage) { PackPreferences.homeTab = pagerState.settledPage }

    var menuPack by remember { mutableStateOf<Long?>(null) }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    val picked = remember { mutableStateListOf<Long>() }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeleteMedia by remember { mutableStateOf(false) }
    var choosePack by remember { mutableStateOf(false) }
    var addSticker by remember { mutableStateOf(false) }
    var addGif by remember { mutableStateOf(false) }

    // Packs sits below the other two tabs, so going to or from it jumps instead of sliding past the GIF page.
    fun showPage(target: Int) {
        scope.launch {
            if (target == PACKS_PAGE || pagerState.currentPage == PACKS_PAGE) pagerState.scrollToPage(target)
            else pagerState.animateScrollToPage(target)
        }
    }

    fun clearSelection() {
        selected.clear()
        picked.clear()
        selecting = false
    }

    fun toggle(id: Long) {
        if (id in selected) selected -= id else selected += id
        if (selected.isEmpty()) selecting = false
    }

    fun togglePicked(id: Long) {
        if (id in picked) picked -= id else picked += id
    }

    BackHandler(enabled = selecting || picked.isNotEmpty()) { clearSelection() }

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

    if (confirmDeleteMedia) ConfirmationDialog(
        title = stringResource(R.string.delete_confirmation_title),
        question = stringResource(
            R.string.library_delete_question,
            picked.size,
            everyPack.count { pack -> pack.stickers.any { it.mediaId in picked } }
        ),
        confirmButton = stringResource(R.string.delete),
        icon = Icons.Filled.Delete,
        danger = true,
        onDismiss = { confirmed ->
            confirmDeleteMedia = false
            if (confirmed) {
                val doomed = library.filter { it.id in picked }
                clearSelection()
                scope.launch { with(context) { StickerRepository.deleteMedia(doomed) } }
            }
        }
    )

    if (choosePack) {
        fun addTo(packIds: List<Long>, ids: List<Long>) {
            scope.launch {
                val added = with(context) { packIds.sumOf { StickerRepository.addToPack(it, ids) } }
                Toast.makeText(context, context.getString(R.string.added_count, added), Toast.LENGTH_SHORT).show()
            }
        }
        ChoosePackSheet(
            media = picked.mapNotNull { id -> library.firstOrNull { it.id == id } },
            packs = everyPack,
            onDismiss = { choosePack = false },
            onAdd = { packIds ->
                val ids = picked.toList()
                choosePack = false
                clearSelection()
                addTo(packIds, ids)
            },
            onNewPack = { name ->
                val ids = picked.toList()
                choosePack = false
                clearSelection()
                scope.launch {
                    // WhatsApp needs an author, so the last one is used, or the app name for the first pack.
                    val publisher = PackPreferences.lastPublisher.ifBlank { context.getString(R.string.app_label) }
                    val pack = with(context) {
                        StickerRepository.insertPack(name, publisher, PresetIcon.entries.first().render(this))
                    }
                    if (pack != null) addTo(listOf(pack.id), ids)
                }
            }
        )
    }

    // A picture, video or link shared by another app goes straight to its editor and into the library.
    var sharedLink by remember { mutableStateOf<String?>(null) }
    sharedLink?.let { url ->
        VideoLinkFlow(0, url, 0, onDismiss = { sharedLink = null }, onFinish = { sharedLink = null })
    }
    var sharedAnimated by remember { mutableStateOf<Uri?>(null) }
    sharedAnimated?.let { uri ->
        ReadyAnimatedFlow(
            uri = uri,
            packId = 0,
            onEdit = {
                sharedAnimated = null
                navigator.navigateTo(GifEditorScreenDestination(kind = GifSourceKind.ANIMATED.name, uris = uri.toString()))
            },
            onFinish = { sharedAnimated = null }
        )
    }
    LaunchedEffect(IncomingImages.uris, IncomingImages.link) {
        val kind = IncomingImages.animatedKind
        when {
            IncomingImages.link != null -> sharedLink = IncomingImages.takeLink()
            IncomingImages.uris.isEmpty() -> Unit
            kind != null -> {
                val uri = IncomingImages.take().first()
                if (kind == GifSourceKind.ANIMATED) {
                    sharedAnimated = uri
                    return@LaunchedEffect
                }
                val end = if (kind == GifSourceKind.VIDEO) minOf(videoDurationMs(context, uri), ANIMATED_MAX_MS.toLong()) else 0L
                navigator.navigateTo(GifEditorScreenDestination(kind = kind.name, uris = uri.toString(), endMs = end))
            }
            else -> navigator.navigateTo(CreateNewStickerScreenDestination())
        }
    }

    Scaffold(
        topBar = {
            if (selecting || picked.isNotEmpty()) StickyTopBar(
                title = stringResource(R.string.format_selected_count, if (selecting) selected.size else picked.size),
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
                        onClick = { if (selecting) confirmDelete = true else confirmDeleteMedia = true }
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
            when {
                selecting -> BottomActionBar(primaryLabel = stringResource(R.string.delete), onPrimary = { confirmDelete = true })
                picked.isNotEmpty() -> BottomActionBar(
                    primaryLabel = stringResource(R.string.library_add_to_pack, picked.size),
                    onPrimary = { choosePack = true }
                )
                else -> BottomActionBar(
                    primaryLabel = stringResource(
                        when (page) {
                            STICKER_PAGE -> R.string.new_sticker
                            GIF_PAGE -> R.string.gif_add
                            else -> R.string.new_pack
                        }
                    ),
                    onPrimary = {
                        when (page) {
                            STICKER_PAGE -> addSticker = true
                            GIF_PAGE -> addGif = true
                            else -> navigator.navigateTo(CreateNewPackScreenDestination)
                        }
                    },
                    primaryModifier = Modifier.testTag("homeFab")
                )
            }
        },
        modifier = modifier
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (!selecting && picked.isEmpty()) Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StickyButton(
                        text = stringResource(R.string.tab_sticker),
                        onClick = { showPage(STICKER_PAGE) },
                        secondary = page != STICKER_PAGE,
                        modifier = Modifier.weight(1f)
                    )
                    StickyButton(
                        text = stringResource(R.string.tab_gif),
                        onClick = { showPage(GIF_PAGE) },
                        secondary = page != GIF_PAGE,
                        modifier = Modifier.weight(1f)
                    )
                }
                StickyButton(
                    text = stringResource(R.string.tab_packs),
                    onClick = { showPage(PACKS_PAGE) },
                    secondary = page != PACKS_PAGE,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !selecting && picked.isEmpty(),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { shownPage ->
                if (shownPage != PACKS_PAGE) {
                    LibraryPage(
                        media = library.filter { it.animated == (shownPage == GIF_PAGE) },
                        empty = stringResource(if (shownPage == GIF_PAGE) R.string.library_empty_gifs else R.string.library_empty_stickers),
                        selected = picked,
                        onClick = {
                            if (picked.isNotEmpty()) togglePicked(it.id)
                            else navigator.navigateTo(StickerScreenDestination(mediaId = it.id))
                        },
                        onLongClick = { togglePicked(it.id) }
                    )
                } else Box(modifier = Modifier.fillMaxSize()) {
                    if (everyPack.isEmpty()) StickerEmpty(modifier = Modifier.align(Alignment.Center))
                    else LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(everyPack, key = { it.pack.id }) {
                            Box(modifier = Modifier.animateItem()) {
                                PackCard(
                                    pack = it,
                                    selected = it.pack.id in selected,
                                    onClick = {
                                        if (selecting) toggle(it.pack.id)
                                        else navigator.navigateTo(StickerPackScreenDestination(packId = it.pack.id))
                                    },
                                    onLongClick = { menuPack = it.pack.id },
                                    onAdd = {
                                        if (selecting) toggle(it.pack.id)
                                        else navigator.navigateTo(PackPickerScreenDestination(packId = it.pack.id))
                                    }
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

    if (addSticker) StickerSourceSheet(packId = 0, onDismiss = { addSticker = false })
    if (addGif) GifSourceSheet(packId = 0, onDismiss = { addGif = false })
}

private const val STICKER_PAGE = 0
private const val GIF_PAGE = 1
private const val PACKS_PAGE = 2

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
