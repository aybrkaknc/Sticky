package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.sp

/** Quiet action without border or shadow, for dialog buttons and inline links. Square, like the rest of the kit. */
@Composable
fun StickyTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    shape = RectangleShape
) {
    val scope = this
    ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp)) { scope.content() }
}
