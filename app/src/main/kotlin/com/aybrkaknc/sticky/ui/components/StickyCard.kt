package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.pressScale
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp


/**
 * Flat card with the same hard black border as [StickyButton]. Pressing it shrinks it slightly.
 * Use [contentModifier] to size the visible card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickyCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    borderWidth: Dp = StickyKit.Border,
    fill: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    val sunk = pressed || holding
    val scope = rememberCoroutineScope()

    Box(modifier = modifier) {
        Box(
            modifier = contentModifier
                .pressScale(sunk)
                .clip(StickyKit.Shape)
                .background(fill)
                .border(borderWidth, StickyKit.ink, StickyKit.Shape)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        holding = true
                        scope.launch {
                            delay(StickyKit.RELEASE_MS)
                            onClick()
                            holding = false
                        }
                    },
                    onLongClick = onLongClick?.let { action -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); action() } }
                ),
            content = content
        )
    }
}
