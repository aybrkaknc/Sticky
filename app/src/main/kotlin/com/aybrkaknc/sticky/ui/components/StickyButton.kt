package com.aybrkaknc.sticky.ui.components

import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind


/**
 * Hard-edged button with a black offset shadow. Pressing it moves the button onto its shadow.
 * [secondary] uses the surface color instead of the amber primary; [containerColor] overrides the fill.
 */
@Composable
fun StickyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    containerColor: Color? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink = !enabled || pressed
    val fill = containerColor ?: if (secondary) MaterialTheme.colorScheme.surfaceContainerHigh else StickyKit.Amber
    val label = if (secondary && containerColor == null) MaterialTheme.colorScheme.onSurface
    else if (fill.luminance() > 0.35f) Color.Black else Color.White
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val step = with(LocalDensity.current) { StickyKit.Shadow.toPx() }

    Box(modifier = modifier.padding(end = StickyKit.Shadow, bottom = StickyKit.Shadow)) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = contentModifier
                .fillMaxWidth()
                .offset(x = if (pressed) StickyKit.Shadow else 0.dp, y = if (pressed) StickyKit.Shadow else 0.dp)
                .let { if (sink) it else it.drawBehind { drawShadow(step, shade) } }
                .background(fill)
                .border(StickyKit.Border, edge)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                .padding(horizontal = StickyKit.ButtonPaddingHorizontal, vertical = StickyKit.ButtonPaddingVertical)
        ) {
            Text(
                text = text.uppercase(),
                modifier = Modifier.clearAndSetSemantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(text)) },
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, letterSpacing = 2.sp),
                color = label,
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawShadow(step: Float, color: Color) {
    drawRect(color, topLeft = Offset(step, step), size = size)
}
