package com.aybrkaknc.sticky.ui.components

import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Square bordered icon button for top bars, with an offset shadow that the press sinks onto. */
@Composable
private fun AppBarActionBox(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val shadow = StickyKit.TileShadow
    val step = with(LocalDensity.current) { shadow.toPx() }

    Box(modifier = modifier.alpha(if (enabled) 1f else 0.38f).padding(horizontal = 4.dp).padding(end = shadow, bottom = shadow)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .offset(x = if (pressed) shadow else 0.dp, y = if (pressed) shadow else 0.dp)
                .let { if (pressed) it else it.drawBehind { stepShadow(shade, step) } }
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(StickyKit.TileBorder, edge)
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
