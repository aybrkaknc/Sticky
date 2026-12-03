package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The screen's main action, pinned to the bottom edge. An optional [secondaryLabel] sits to its left,
 * an optional [extraLabel] sits on its own row above it.
 */
@Composable
fun BottomActionBar(
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryModifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    primaryColor: Color? = null,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    extraLabel: String? = null,
    onExtra: () -> Unit = {},
    extraColor: Color? = null
) = Column(
    verticalArrangement = Arrangement.spacedBy(7.dp),
    modifier = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background)
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp)
) {
    if (extraLabel != null) StickyButton(
        text = extraLabel,
        onClick = onExtra,
        containerColor = extraColor,
        modifier = Modifier.fillMaxWidth()
    )

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
            containerColor = primaryColor,
            modifier = Modifier.weight(if (secondaryLabel != null) 1.4f else 1f),
            contentModifier = primaryModifier
        )
    }
}
