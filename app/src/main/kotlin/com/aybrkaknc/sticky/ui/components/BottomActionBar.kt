package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The screen's main action, pinned to the bottom edge. An optional [secondaryLabel] sits to its left. */
@Composable
fun BottomActionBar(
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryModifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {}
) = Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background)
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp)
) {
    if (secondaryLabel != null) StickyButton(
        text = secondaryLabel,
        onClick = onSecondary,
        secondary = true,
        modifier = Modifier.weight(1f)
    )

    StickyButton(
        text = primaryLabel,
        onClick = onPrimary,
        enabled = primaryEnabled,
        modifier = Modifier.weight(if (secondaryLabel != null) 1.4f else 1f),
        contentModifier = primaryModifier
    )
}
