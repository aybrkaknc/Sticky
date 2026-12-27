package com.aybrkaknc.sticky.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Bordered progress bar. Pass [progress] (0 to 1) for a known amount, or null to slide a block back and forth. */
@Composable
fun StickyProgress(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(StickyKit.Shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape)
    ) {
        if (progress != null) Box(
            modifier = Modifier.fillMaxHeight().fillMaxWidth(progress().coerceIn(0f, 1f)).background(StickyKit.Amber)
        ) else {
            val shift by rememberInfiniteTransition(label = "stickyProgress").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing), RepeatMode.Reverse),
                label = "stickyProgressShift"
            )
            val block = maxWidth * BLOCK
            Box(
                modifier = Modifier.offset(x = (maxWidth - block) * shift).width(block).fillMaxHeight().background(StickyKit.Amber)
            )
        }
    }
}

private const val BLOCK = 0.3f
