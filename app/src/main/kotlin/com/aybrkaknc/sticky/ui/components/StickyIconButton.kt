package com.aybrkaknc.sticky.ui.components

import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.pressScale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Flat round amber icon button with a hard border. Pressing it shrinks it slightly. */
@Suppress("ModifierClickableOrder") // The touch area is already clipped; the layers after it only draw.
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

    Box(modifier = modifier.padding(end = 8.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .pressScale(pressed)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                // Ring first, amber inside it: a border drawn over an amber disc lets the amber bleed past its edge.
                .background(edge, CircleShape)
                .padding(StickyKit.Border)
                .background(StickyKit.Amber, CircleShape)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = Color.Black, modifier = Modifier.size(24.dp))
        }
    }
}
