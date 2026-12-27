package com.aybrkaknc.sticky.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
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
 * Sticky design tokens: hard border and flat fill on buttons, cards and dialogs (buttons and cards shrink
 * slightly on press), hard offset shadow on snackbars, text fields and sticker titles.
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

    /** Corner radius of bordered surfaces. */
    val Radius: Dp = 8.dp

    /** Corner radius of elements too small for [Radius]. */
    val SmallRadius: Dp = 4.dp
    val Shape = RoundedCornerShape(Radius)
    val SmallShape = RoundedCornerShape(SmallRadius)
    val ButtonPaddingHorizontal: Dp = 16.dp
    val ButtonPaddingVertical: Dp = 10.dp
    const val PRESS_MS: Int = 120
    const val RELEASE_MS: Long = 190L
    const val PRESS_SCALE: Float = 0.97f
}

/** Flat press feedback for buttons and cards: the control shrinks slightly while [pressed]. */
@Composable
fun Modifier.pressScale(pressed: Boolean): Modifier {
    val scale by animateFloatAsState(if (pressed) StickyKit.PRESS_SCALE else 1f, tween(StickyKit.PRESS_MS), label = "pressScale")
    return this.scale(scale)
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
