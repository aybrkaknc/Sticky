package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Dropdown menu in the hard-edge style: square corners, ink border, no soft elevation. */
@Composable
fun StickyDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) = DropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    shape = RectangleShape,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    border = BorderStroke(StickyKit.Border, StickyKit.ink),
    content = content
)
