package com.aybrkaknc.sticky.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType

/**
 * Dialog in the hard-shadow style: tilted badge, sticker title, body, then [DialogButton]s.
 * [danger] turns the badge red; use [DialogButton] with `danger = true` for the destructive action.
 * [confirmButton] sits last, on the right.
 */
@Composable
fun StickyDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable RowScope.() -> Unit)? = null,
    badge: ImageVector? = null,
    danger: Boolean = false,
    title: String? = null,
    text: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest) {
        StickyDialogFrame(modifier = modifier) {
            if (badge != null || title != null) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                badge?.let { DialogBadge(it, danger) }
                title?.let { StickerTitle(title = it, style = StickyType.B2, strokeWidth = 5.dp, shadowOffset = 3.dp, modifier = Modifier.weight(1f)) }
            }
            text?.let { ProvideTextStyle(MaterialTheme.typography.bodyMedium) { it() } }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                dismissButton?.invoke(this)
                confirmButton()
            }
        }
    }
}

/** Dialog action. [danger] paints it red, [secondary] uses the surface color; otherwise amber. */
@Composable
fun RowScope.DialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    danger: Boolean = false
) = StickyButton(
    text = text,
    onClick = onClick,
    enabled = enabled,
    secondary = secondary,
    containerColor = if (danger) DangerRed else null,
    fontSize = 13.sp,
    horizontalPadding = 6.dp,
    modifier = modifier.weight(1f)
)

private val DangerRed = Color(0xFFF2545B)

/** Tilted sticker square holding the dialog's icon. */
@Composable
private fun DialogBadge(icon: ImageVector, danger: Boolean) {
    val step = with(LocalDensity.current) { 3.dp.toPx() }
    val shade = StickyKit.shadow
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .rotate(-8f)
            .size(46.dp)
            .drawBehind { stepShadow(shade, step, 12.dp.toPx()) }
            .clip(RoundedCornerShape(12.dp))
            .background(if (danger) DangerRed else StickyKit.Amber)
            .border(3.dp, Color.Black, RoundedCornerShape(12.dp))
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = if (danger) Color.White else Color.Black, modifier = Modifier.size(24.dp))
    }
}

/** The bordered, shadowed panel inside a dialog window. Use it when a dialog needs its own layout. */
@Composable
fun StickyDialogFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val step = with(LocalDensity.current) { StickyKit.Shadow.toPx() }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(DIALOG_MS)) }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    alpha = appear.value
                    scaleX = 0.94f + 0.06f * appear.value
                    scaleY = 0.94f + 0.06f * appear.value
                }
                .padding(end = StickyKit.Shadow, bottom = StickyKit.Shadow)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .drawBehind { stepShadow(shade, step) }
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(StickyKit.Border, edge)
                    .padding(20.dp),
                content = content
            )
        }
    }
}

private const val DIALOG_MS = 160
