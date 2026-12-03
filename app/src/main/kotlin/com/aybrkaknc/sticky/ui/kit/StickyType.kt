package com.aybrkaknc.sticky.ui.kit

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.ui.theme.poppinsFamily

/**
 * Sticky heading scale. Every title in the app uses one of these three, so size and weight stay the same everywhere.
 * B1 is the screen title, B2 a section or card title, B3 a sub title or entry title.
 */
object StickyType {
    private fun heading(size: Int, line: Int, weight: FontWeight) = TextStyle(
        fontFamily = poppinsFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    val B1 = heading(size = 28, line = 36, weight = FontWeight.Bold)
    val B2 = heading(size = 20, line = 28, weight = FontWeight.SemiBold)
    val B3 = heading(size = 16, line = 24, weight = FontWeight.SemiBold)
}
