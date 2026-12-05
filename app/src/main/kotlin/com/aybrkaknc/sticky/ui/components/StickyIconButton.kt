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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Round amber icon button with a hard border and offset shadow. Pressing it sinks onto its shadow. */
@Composable
fun StickyIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val shadow = StickyKit.TileShadow
    val step = with(LocalDensity.current) { shadow.toPx() }

    Box(modifier = modifier.padding(end = shadow + 8.dp, bottom = shadow)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .offset(x = if (pressed) shadow else 0.dp, y = if (pressed) shadow else 0.dp)
                .let {
                    if (pressed) it else it.drawBehind {
                        stepShadow(shade, step, size.minDimension / 2)
                    }
                }
                .clip(CircleShape)
                .background(StickyKit.Amber)
                .border(StickyKit.Border, edge, CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = Color.Black, modifier = Modifier.size(24.dp))
        }
    }
}
