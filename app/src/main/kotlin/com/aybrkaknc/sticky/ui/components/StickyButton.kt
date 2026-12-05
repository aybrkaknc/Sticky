package com.aybrkaknc.sticky.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.stepShadow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind


/**
 * Hard-edged button with a black offset shadow. Pressing it moves the button onto its shadow.
 * [compact] shrinks the text, padding, border and shadow for dense editor rows.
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
    containerColor: Color? = null,
    compact: Boolean = false,
    fontSize: TextUnit = TextUnit.Unspecified,
    horizontalPadding: Dp = Dp.Unspecified
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val sink = !enabled || pressed
    val targetFill = containerColor ?: if (secondary) MaterialTheme.colorScheme.surfaceContainerHigh else StickyKit.Amber
    val targetLabel = if (secondary && containerColor == null) MaterialTheme.colorScheme.onSurface
    else if (targetFill.luminance() > 0.35f) Color.Black else Color.White
    val fill by animateColorAsState(targetFill, tween(150), label = "buttonFill")
    val label by animateColorAsState(targetLabel, tween(150), label = "buttonLabel")
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val shadow = if (compact) StickyKit.TileShadow else StickyKit.Shadow
    val border = if (compact) StickyKit.TileBorder else StickyKit.Border
    val step = with(LocalDensity.current) { shadow.toPx() }

    Box(modifier = modifier.padding(end = shadow, bottom = shadow)) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = contentModifier
                .fillMaxWidth()
                .offset(x = if (pressed) shadow else 0.dp, y = if (pressed) shadow else 0.dp)
                .let { if (sink) it else it.drawBehind { drawShadow(step, shade) } }
                .background(fill)
                .border(border, edge)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
                .padding(
                    horizontal = if (horizontalPadding != Dp.Unspecified) horizontalPadding else if (compact) 10.dp else StickyKit.ButtonPaddingHorizontal,
                    vertical = if (compact) 6.dp else StickyKit.ButtonPaddingVertical
                )
        ) {
            Text(
                text = text.uppercase(),
                modifier = Modifier.clearAndSetSemantics { this[SemanticsProperties.Text] = listOf(AnnotatedString(text)) },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = if (fontSize != TextUnit.Unspecified) fontSize else if (compact) 12.sp else 16.sp,
                    letterSpacing = if (compact) 1.sp else 2.sp
                ),
                color = label,
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawShadow(step: Float, color: Color) {
    stepShadow(color, step)
}
