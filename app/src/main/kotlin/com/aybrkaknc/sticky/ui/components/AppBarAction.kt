package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.pressScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Flat square bordered icon button for top bars. Pressing it shrinks it slightly. */
@Composable
private fun AppBarActionBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val edge = StickyKit.ink

    Box(modifier = modifier.alpha(if (enabled) 1f else 0.38f).padding(horizontal = 4.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .pressScale(pressed)
                .clip(StickyKit.Shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(StickyKit.TileBorder, edge, StickyKit.Shape)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
        ) { icon() }
    }
}

@Composable
fun AppBarAction(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) = AppBarActionBox(onClick, modifier, enabled) {
    Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
}

@Composable
fun AppBarAction(
    painter: Painter,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) = AppBarActionBox(onClick, modifier, enabled) {
    Icon(painter = painter, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
}
