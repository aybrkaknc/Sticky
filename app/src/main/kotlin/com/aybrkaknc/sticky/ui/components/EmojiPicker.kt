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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.R

private val categories @Composable get() = mapOf(
    stringResource(R.string.happy) to listOf(
        "😀",
        "😃",
        "😄",
        "😁",
        "😆",
        "😅",
        "😂",
        "🤣",
        "🙂",
        "😛",
        "😝",
        "😜",
        "🤪",
        "🤗",
        "😺",
        "😸",
        "😹",
        "☺",
        "😌",
        "😉",
        "🤗",
        "😊",
        "👋"
    ),
    stringResource(R.string.love) to listOf(
        "❤",
        "😍",
        "😘",
        "💕",
        "😻",
        "💑",
        "👩‍❤‍👩",
        "👨‍❤‍👨",
        "💏",
        "👩‍❤‍💋‍👩",
        "👨‍❤‍💋‍👨",
        "🧡",
        "💛",
        "💚",
        "💙",
        "💜",
        "🖤",
        "💔",
        "❣",
        "💞",
        "💓",
        "💗",
        "💖",
        "💘",
        "💝",
        "💟",
        "♥",
        "💌",
        "💋",
        "👩‍❤️‍💋‍👩",
        "👨‍❤️‍💋‍👨",
        "👩‍❤️‍👨",
        "👩‍❤️‍👩",
        "👨‍❤️‍👨",
        "👩‍❤️‍💋‍👨",
        "👬",
        "👭",
        "👫",
        "🥰",
        "😚",
        "😙",
        "👄",
        "🌹",
        "😽",
        "❣️"
    ),
    stringResource(R.string.sad) to listOf(
        "☹",
        "😣",
        "😖",
        "😫",
        "😩",
        "😢",
        "😭",
        "😞",
        "😔",
        "😟",
        "😕",
        "😤",
        "😠",
        "😥",
        "😰",
        "😨",
        "😿",
        "😾",
        "😓",
        "🙍‍♂",
        "🙍‍♀",
        "💔",
        "🙁",
        "🥺",
        "🤕",
        "☔️",
        "⛈",
        "🌩",
        "🌧"
    ),
    stringResource(R.string.angry) to listOf(
        "😯",
        "😦",
        "😧",
        "😮",
        "😲",
        "🙀",
        "😱",
        "🤯",
        "😳",
        "❗",
        "❕",
        "🤬",
        "😡",
        "😠",
        "🙄",
        "👿",
        "😾",
        "😤",
        "💢",
        "👺",
        "🗯️",
        "😒",
        "🥵"
    ),
    stringResource(R.string.party) to listOf(
        "🎊",
        "🎉",
        "🎁",
        "🎈",
        "👯‍♂️",
        "👯",
        "👯‍♀️",
        "💃",
        "🕺",
        "🔥",
        "⭐️",
        "✨",
        "💫",
        "🎇",
        "🎆",
        "🍻",
        "🥂",
        "🍾",
        "🎂",
        "🍰"
    )
)

@Composable
fun StickerEmojiPicker(
    onPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
    gridCells: Int = 8
) {
    val categories = categories.entries.toList()
    var selected by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxWidth()) {
        ScrollableTabRow(selectedTabIndex = selected, edgePadding = 0.dp) {
            categories.forEachIndexed { index, (name, _) ->
                Tab(
                    selected = selected == index,
                    onClick = { selected = index },
                    text = { Text(text = name, maxLines = 1) }
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(gridCells),
            modifier = Modifier
                .fillMaxWidth()
                .height(PICKER_HEIGHT)
                .padding(top = 8.dp)
        ) {
            items(categories[selected].value) { emoji ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clickable { onPicked(emoji) }
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                }
            }
        }
    }
}

private val PICKER_HEIGHT = 168.dp
