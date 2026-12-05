package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.aybrkaknc.sticky.ui.kit.PressHaptic
import com.aybrkaknc.sticky.ui.kit.stepShadow
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp


/**
 * Card with the same hard black border and offset shadow as [StickyButton]. Pressing it sinks onto the shadow.
 * Use [contentModifier] to size the visible card; [modifier] also reserves room for the shadow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickyCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shadow: Dp = StickyKit.Shadow,
    borderWidth: Dp = StickyKit.Border,
    fill: Color = MaterialTheme.colorScheme.surfaceContainer,
    shadowColor: Color = StickyKit.shadow,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    PressHaptic(pressed)
    val haptic = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { shadow.toPx() }
    var holding by remember { mutableStateOf(false) }
    val sunk = pressed || holding
    val scope = rememberCoroutineScope()
    val sink by animateDpAsState(
        targetValue = if (sunk) shadow else 0.dp,
        animationSpec = tween(durationMillis = StickyKit.PRESS_MS),
        label = "stickyCardSink"
    )

    Box(modifier = modifier.padding(end = shadow, bottom = shadow)) {
        Box(
            modifier = contentModifier
                .offset(x = sink, y = sink)
                .let { if (sunk) it else it.drawBehind { stepShadow(shadowColor, step) } }
                .background(fill)
                .border(borderWidth, StickyKit.ink)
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
