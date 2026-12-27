package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp

private const val DISABLED_ALPHA = 0.38f

/**
 * One tool bar button: the icon and its label together, inside one highlight that hugs both.
 * The bar spreads these buttons so the gaps between the highlights are equal.
 */
@Composable
fun ToolBarButton(
    icon: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    accent: Boolean = false
) {
    val base = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val tint = when {
        selected -> Color.Black
        enabled -> base
        else -> base.copy(alpha = DISABLED_ALPHA)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(StickyKit.Shape)
            .background(if (selected) StickyKit.Amber else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(StickyKit.TileBorder, if (enabled) StickyKit.ink else StickyKit.ink.copy(alpha = DISABLED_ALPHA), StickyKit.Shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(painter = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}
