package com.aybrkaknc.sticky.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.ui.components.EmojiData
import com.aybrkaknc.sticky.ui.components.EmojiGroup
import com.aybrkaknc.sticky.ui.components.MediaTile
import com.aybrkaknc.sticky.ui.components.StickySearchField

/** The library tab of one kind: a search box over every picture of that kind. */
@Composable
fun LibraryPage(
    media: List<Media>,
    empty: String,
    selected: List<Long>,
    onClick: (Media) -> Unit,
    onLongClick: (Media) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val groups by produceState(emptyList<EmojiGroup>()) { value = EmojiData.load(context) }
    val shown = remember(media, query, groups) { matching(media, query, groups) }

    Column(modifier.fillMaxSize()) {
        if (media.isNotEmpty()) StickySearchField(
            value = query,
            onValueChange = { query = it },
            hint = stringResource(R.string.library_search),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        if (shown.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                text = if (media.isEmpty()) empty else stringResource(R.string.gif_yt_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(shown, key = { it.id }) {
                MediaTile(
                    media = it,
                    onClick = { onClick(it) },
                    onLongClick = { onLongClick(it) },
                    order = selected.indexOf(it.id).takeIf { index -> index >= 0 }?.plus(1)
                )
            }
        }
    }
}

/** Pictures whose name contains [query], or that carry an emoji the query describes. */
private fun matching(media: List<Media>, query: String, groups: List<EmojiGroup>): List<Media> {
    val text = query.trim()
    if (text.isEmpty()) return media
    val emojis = EmojiData.search(groups, text).mapTo(HashSet()) { it.emoji }
    val name = EmojiData.fold(text)
    return media.filter { item ->
        name in EmojiData.fold(item.name) || item.emojis.any { it == text || it in emojis }
    }
}
