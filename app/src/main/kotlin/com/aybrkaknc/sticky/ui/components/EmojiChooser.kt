package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Up to [max] emoji slots (tap one to clear it) above the full emoji picker. */
@Composable
fun EmojiChooser(
    emojis: List<String>,
    onChange: (List<String>) -> Unit,
    max: Int,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            for (index in 0 until max) {
                val emoji = emojis.getOrNull(index)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(StickyKit.Shape)
                        .background(if (emoji != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                        .border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape)
                        .clickable(enabled = emoji != null) { onChange(emojis.filterIndexed { i, _ -> i != index }) }
                ) { Text(text = emoji ?: "+", fontSize = 26.sp) }
            }
        }
        StickerEmojiPicker(onPicked = { picked ->
            if (emojis.size < max && picked !in emojis) onChange(emojis + picked)
        })
    }
}
