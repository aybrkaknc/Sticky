package com.aybrkaknc.sticky.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.aybrkaknc.sticky.ui.kit.StickyType

@Composable
fun TopAppBarTitle(
    title: String,
    modifier: Modifier = Modifier
) = Text(
    text = title,
    style = StickyType.B1,
    softWrap = false,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
)
