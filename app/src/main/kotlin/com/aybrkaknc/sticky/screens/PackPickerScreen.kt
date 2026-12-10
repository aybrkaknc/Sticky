@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aybrkaknc.sticky.screens

import java.util.Locale
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.screens.gif.GifSourceSheet
import com.aybrkaknc.sticky.screens.sticker.StickerSourceSheet
import com.aybrkaknc.sticky.stickers.MAX_PACK_STICKERS
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.MediaTile
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.safeBack
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import kotlinx.coroutines.launch

private enum class Kind { ALL, STICKER, GIF }

/** Fills a pack from the library. Pictures made from here go into the library and into this pack. */
@Destination<RootGraph>
@Suppress("ModifierMissing")
@Composable
fun PackPickerScreen(packId: Long) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val pack by Database.pack(packId).collectAsState(initial = null)
    val library by remember { Database.library() }.collectAsState(initial = emptyList())
    val selected = remember { mutableStateListOf<Long>() }
    var kind by rememberSaveable { mutableIntStateOf(Kind.ALL.ordinal) }
    var addSticker by remember { mutableStateOf(false) }
    var addGif by remember { mutableStateOf(false) }

    val held = pack?.stickers.orEmpty().map { it.mediaId }.toSet()
    val free = MAX_PACK_STICKERS - held.size
    val shown = library.filter {
        it.id !in held && when (Kind.entries[kind]) {
            Kind.ALL -> true
            Kind.STICKER -> !it.animated
            Kind.GIF -> it.animated
        }
    }

    Scaffold(
        topBar = { StickyTopBar(title = stringResource(R.string.library_name).uppercase(Locale.getDefault())) },
        bottomBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                Text(
                    text = stringResource(R.string.pack_count_label, held.size + selected.size, MAX_PACK_STICKERS),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    StickyButton(
                        text = stringResource(R.string.new_sticker),
                        onClick = { addSticker = true },
                        secondary = true,
                        compact = true,
                        enabled = free > 0,
                        modifier = Modifier.weight(1f)
                    )
                    StickyButton(
                        text = stringResource(R.string.gif_add),
                        onClick = { addGif = true },
                        secondary = true,
                        compact = true,
                        enabled = free > 0,
                        modifier = Modifier.weight(1f)
                    )
                }
                BottomActionBar(
                    primaryLabel = stringResource(R.string.library_add_to_pack, selected.size),
                    primaryEnabled = selected.isNotEmpty(),
                    onPrimary = {
                        scope.launch {
                            val added = with(context) { StickerRepository.addToPack(packId, selected.toList()) }
                            Toast.makeText(context, context.getString(R.string.added_count, added), Toast.LENGTH_SHORT).show()
                            navigator.safeBack()
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(Modifier.fillMaxSize().padding(paddingValues)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                Kind.entries.forEach {
                    FilterChip(
                        selected = kind == it.ordinal,
                        onClick = { kind = it.ordinal },
                        label = {
                            Text(
                                stringResource(
                                    when (it) {
                                        Kind.ALL -> R.string.gif_search_all
                                        Kind.STICKER -> R.string.tab_sticker
                                        Kind.GIF -> R.string.tab_gif
                                    }
                                )
                            )
                        }
                    )
                }
            }
            if (shown.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.picker_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(shown, key = { it.id }) {
                    MediaTile(
                        media = it,
                        order = selected.indexOf(it.id).takeIf { index -> index >= 0 }?.plus(1),
                        onClick = {
                            if (it.id in selected) selected -= it.id
                            else if (selected.size < free) selected += it.id
                        }
                    )
                }
            }
        }
    }

    // New pictures go to the library, so they show up here and can be picked like the rest.
    if (addSticker) StickerSourceSheet(packId = 0, onDismiss = { addSticker = false })
    if (addGif) GifSourceSheet(packId = 0, onDismiss = { addGif = false })
}
