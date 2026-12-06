package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.preferences.PackPreferences

private const val RECENT_ICON = "🕘"
private const val RECENT_MAX = 24

@Composable
fun StickerEmojiPicker(
    onPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
    gridCells: Int = 8
) {
    val context = LocalContext.current
    val groups by produceState(emptyList<EmojiGroup>()) { value = EmojiData.load(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIcon by rememberSaveable { mutableStateOf("") }
    val recent = PackPreferences.recentEmojis.split(' ').filter { it.isNotEmpty() }

    val tabs = buildList {
        if (recent.isNotEmpty()) add(RECENT_ICON to recent)
        groups.forEach { group -> add(group.icon to group.items.map { it.emoji }) }
    }
    val selected = tabs.indexOfFirst { it.first == selectedIcon }.coerceAtLeast(0)
    val searching = query.isNotBlank()
    val shown = if (searching) remember(groups, query) { EmojiData.search(groups, query).map { it.emoji } }
    else tabs.getOrNull(selected)?.second.orEmpty()

    fun pick(emoji: String) {
        onPicked(emoji)
        PackPreferences.recentEmojis = (listOf(emoji) + recent.filter { it != emoji }).take(RECENT_MAX).joinToString(" ")
    }

    Column(modifier = modifier.fillMaxWidth()) {
        StickySearchField(
            value = query,
            onValueChange = { query = it },
            hint = stringResource(R.string.emoji_search),
            modifier = Modifier.fillMaxWidth()
        )
        if (!searching && tabs.isNotEmpty()) ScrollableTabRow(selectedTabIndex = selected, edgePadding = 0.dp) {
            tabs.forEachIndexed { index, (icon, _) ->
                Tab(
                    selected = selected == index,
                    onClick = { selectedIcon = icon },
                    text = { Text(text = icon, fontSize = 20.sp, maxLines = 1) }
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(PICKER_HEIGHT).padding(top = 8.dp)) {
            if (searching && shown.isEmpty()) Text(
                text = stringResource(R.string.emoji_no_results),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) else LazyVerticalGrid(columns = GridCells.Fixed(gridCells), modifier = Modifier.fillMaxWidth()) {
                items(shown, key = { it }) { emoji ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clickable { pick(emoji) }
                    ) {
                        Text(text = emoji, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}

private val PICKER_HEIGHT = 216.dp
