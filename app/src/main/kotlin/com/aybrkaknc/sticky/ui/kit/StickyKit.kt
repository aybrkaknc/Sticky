package com.aybrkaknc.sticky.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    private val InkDark = Color(0xFFEBE0D9)

    /** Border and shadow color: black on a light background, cream on a dark one so the edge stays visible. */
    val ink: Color
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) InkLight else InkDark

    private val ShadowDark = Color(0xFF6A3C00)

    /** Offset shadow color: black on a light background, deep amber on a dark one where black or cream looks harsh. */
    val shadow: Color
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) InkLight else ShadowDark

    val Border: Dp = 3.dp
    val Shadow: Dp = 5.dp
    val TileBorder: Dp = 2.dp
    val TileShadow: Dp = 3.dp
    val ButtonPaddingHorizontal: Dp = 16.dp
    val ButtonPaddingVertical: Dp = 10.dp
    const val PRESS_MS: Int = 120
    const val RELEASE_MS: Long = 190L
}
