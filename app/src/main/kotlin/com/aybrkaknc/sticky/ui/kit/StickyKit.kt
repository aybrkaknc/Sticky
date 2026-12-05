package com.aybrkaknc.sticky.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sticky design tokens for the hard-shadow style: hard border, offset shadow, press sinks onto the shadow.
 * Buttons and cards read these values so the whole app keeps one look.
 */
object StickyKit {
    /** Primary button fill. Same amber in both themes so the brand stays recognizable. */
    val Amber: Color = Color(0xFFFFB872)
    private val InkLight = Color.Black
    private val InkDark = Color(0xFF2C2831)

    /** Border color: black on a light background, a dark violet-grey on a dark one. */
    val ink: Color
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) InkLight else InkDark

    /** Deep amber, used where a bright amber shadow would merge with an amber fill. */
    val DeepAmber = Color(0xFF6A3C00)

    /** Offset shadow color: black on a light background, bright amber on a dark one. */
    val shadow: Color
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) InkLight else Amber

    val Border: Dp = 3.dp
    val Shadow: Dp = 5.dp
    val TileBorder: Dp = 2.dp
    val TileShadow: Dp = 3.dp
    val ButtonPaddingHorizontal: Dp = 16.dp
    val ButtonPaddingVertical: Dp = 10.dp
    const val PRESS_MS: Int = 120
    const val RELEASE_MS: Long = 190L
}

private val STEP_ALPHAS = floatArrayOf(1f, 0.6f, 0.3f)

/** Hard offset shadow in three steps that fade out with distance; [step] is the full offset in px. */
fun DrawScope.stepShadow(color: Color, step: Float, corner: Float = 0f) {
    var inner: Path? = null
    for (i in 1..STEP_ALPHAS.size) {
        val offset = step * i / STEP_ALPHAS.size
        val path = Path().apply {
            addRoundRect(RoundRect(offset, offset, offset + size.width, offset + size.height, CornerRadius(corner)))
        }
        val tint = color.copy(alpha = color.alpha * STEP_ALPHAS[i - 1])
        val previous = inner
        if (previous == null) drawPath(path, tint) else clipPath(previous, ClipOp.Difference) { drawPath(path, tint) }
        inner = path
    }
}

/** A light tick the moment a hard-edged control is pressed. */
@Composable
fun PressHaptic(pressed: Boolean) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(pressed) { if (pressed) haptic.performHapticFeedback(HapticFeedbackType.ContextClick) }
}
