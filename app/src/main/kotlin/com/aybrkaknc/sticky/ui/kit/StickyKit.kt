package com.aybrkaknc.sticky.ui.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sticky design tokens for the hard-shadow style: black border, offset black shadow, press sinks onto the shadow.
 * Buttons and cards read these values so the whole app keeps one look.
 */
object StickyKit {
    val Ink: Color = Color.Black
    val Border: Dp = 3.dp
    val Shadow: Dp = 5.dp
    val TileBorder: Dp = 2.dp
    val TileShadow: Dp = 3.dp
    val ButtonPaddingHorizontal: Dp = 16.dp
    val ButtonPaddingVertical: Dp = 10.dp
    const val PRESS_MS: Int = 120
    const val RELEASE_MS: Long = 190L
}
