package com.aybrkaknc.sticky.ui.components

import java.util.Locale
import com.bumptech.glide.integration.compose.CrossFade
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateListOf
import kotlin.math.pow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

private const val MAX_SLOTS = 7
private const val MIN_SLOTS = 3
private const val TOP_Z = 100f
private val FAN_ANGLES = floatArrayOf(-6f, 4f, -3f, 6f)
private val TILE = 42.dp
private val TILE_OVERLAP = 10.dp
private val PLUS_GAP = 12.dp
private val TILE_BORDER = 1.5.dp

/**
 * A pack on the home screen. Row one: tilted tray icon and sticker-style name. Row two: a fan of up to seven slots
 * (first stickers, then dashed empties; fewer on narrow cards) and a straight plus tile pinned to the right, 12dp
 * clear of the fan, that reads +N when the pack holds more stickers than slots.
 */
@OptIn(ExperimentalGlideComposeApi::class, ExperimentalFoundationApi::class)
@Composable
fun PackCard(
    pack: StickerPackWithStickers,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val context = LocalContext.current
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val edge = if (light) StickyKit.ink else StickyKit.Amber
    val total = pack.stickers.size
    val pop = remember { PlusPop() }
    val scope = rememberCoroutineScope()
    val cardCoords = remember { PopCoords() }
    val cardFill = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer

    StickyCard(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().onGloballyPositioned { cardCoords.value = it }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.firstOrNull { it.changedToDown() }?.let { down ->
                        cardCoords.value?.takeIf { it.isAttached }?.let { pop.ripple(it.localToWindow(down.position), scope) }
                    }
                    if (event.changes.any { it.changedToUp() }) scope.launch { pop.spring() }
                }
            }
        },
        contentModifier = Modifier.fillMaxWidth(),
        fill = cardFill
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TrayIcon(
                    model = context.resolveStickerImage(pack.pack.trayImageFile),
                    size = 44.dp,
                    modifier = Modifier.rotate(-6f)
                )
                StickerTitle(
                    title = pack.pack.name.uppercase(Locale.getDefault()),
                    style = StickyType.B2,
                    strokeWidth = 5.dp,
                    shadowOffset = 3.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                val fanWidth = maxWidth - TILE - PLUS_GAP
                val slots = ((fanWidth - TILE) / (TILE - TILE_OVERLAP)).toInt().plus(1).coerceIn(MIN_SLOTS, MAX_SLOTS)
                val overlap = ((TILE * slots - fanWidth) / (slots - 1)).coerceIn(0.dp, TILE_OVERLAP)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(-overlap), modifier = Modifier.weight(1f)) {
                        for (index in 0 until slots) {
                            val sticker = pack.stickers.getOrNull(index)
                            if (sticker == null) EmptySlot(index, light, cardFill) else FanTile(index, edge) {
                                val file = context.resolveStickerImage(sticker.imageFileName)
                                if (pack.pack.animatedStickerPack && isAnimatedWebp(file)) AnimatedWebpImage(
                                    file = file,
                                    side = 96,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                ) else GlideImage(
                                    model = file,
                                    contentDescription = null,
                                    transition = CrossFade,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                        }
                    }
                    FanTile(
                        0,
                        Color.Black,
                        fill = StickyKit.Amber,
                        straight = true,
                        borderWidth = 2.5.dp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = pop.scale.value
                            scaleY = pop.scale.value
                            rotationZ = pop.turn.value
                        }.clickable(onClick = onAdd)
                    ) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .onGloballyPositioned { pop.tile.value = it }
                                .drawBehind { pop.draw(this) }
                        )
                        if (total > slots) Text(
                            text = "+${total - slots}",
                            style = StickyType.B3.copy(color = Color.Black),
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.Center)
                        ) else Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FanTile(
    index: Int,
    edge: Color,
    modifier: Modifier = Modifier,
    fill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    straight: Boolean = false,
    borderWidth: Dp = TILE_BORDER,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .zIndex(if (straight) TOP_Z + 1f else TOP_Z - index)
            .size(TILE)
            .rotate(if (straight) 0f else FAN_ANGLES[index % FAN_ANGLES.size])
            .clip(shape)
            .background(fill)
            .border(borderWidth, edge, shape),
        content = content
    )
}

/** An unfilled slot in the fan: dashed outline over the card colour. */
@Composable
private fun EmptySlot(index: Int, light: Boolean, cardFill: Color) {
    val base = if (light) Color.Black else StickyKit.Amber
    val baseAlpha = if (light) 0.6f else 0.5f
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .zIndex(TOP_Z - index)
            .size(TILE)
            .rotate(FAN_ANGLES[index % FAN_ANGLES.size])
            .background(cardFill, shape)
            .drawBehind {
                drawRoundRect(
                    color = base.copy(alpha = baseAlpha),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(
                        width = TILE_BORDER.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))
                    )
                )
            }
    )
}

private class PopCoords {
    var value: LayoutCoordinates? = null
}

private class PopWave(val window: Offset) {
    val progress = Animatable(0f)
}

private class PopRing(val lagDp: Float, val widthDp: Float, val color: Color, val alpha: Float)

private const val POP_MS = 900
private const val POP_DP_PER_MS = 0.1f
private const val POP_GLOW_MS = 300f
private const val POP_GLOW_DP = 12f
private val PopLight = Color(0xFFFFF3E6)
private val PopDark = Color(0xFFB8561A)
private val PopRings = listOf(
    PopRing(0f, 6f, PopLight, 1f),
    PopRing(8f, 4.5f, PopDark, 0.8f),
    PopRing(15f, 3.4f, PopLight, 0.65f),
    PopRing(21f, 2.4f, PopDark, 0.45f)
)

/**
 * Press effect for the plus tile: pressing sends a water ripple across the tile from the touch point,
 * releasing makes the tile spring out with a quarter turn.
 */
private class PlusPop {
    val scale = Animatable(1f)
    val turn = Animatable(0f)
    val tile = PopCoords()
    private val waves = mutableStateListOf<PopWave>()

    fun ripple(window: Offset, scope: CoroutineScope) {
        val wave = PopWave(window)
        waves.add(wave)
        scope.launch {
            wave.progress.animateTo(1f, tween(POP_MS, easing = LinearEasing))
            waves.remove(wave)
        }
    }

    suspend fun spring() = coroutineScope {
        launch {
            scale.snapTo(1f)
            scale.animateTo(1f, keyframes {
                durationMillis = 520
                1.25f at 208 using FastOutSlowInEasing
                0.96f at 390
            })
        }
        launch {
            turn.snapTo(0f)
            turn.animateTo(90f, keyframes {
                durationMillis = 520
                86f at 208 using FastOutSlowInEasing
                80f at 390
            })
            turn.snapTo(0f)
        }
    }

    fun draw(scope: DrawScope) = with(scope) {
        val layer = tile.value?.takeIf { it.isAttached } ?: return@with
        val dp = 1.dp.toPx()
        for (wave in waves) {
            val age = wave.progress.value * POP_MS
            val center = layer.windowToLocal(wave.window)
            val fade = (1f - wave.progress.value).pow(1.6f)
            val front = age * POP_DP_PER_MS * dp
            for (ring in PopRings) {
                val radius = front - ring.lagDp * dp
                if (radius <= 0f) continue
                drawCircle(
                    color = ring.color.copy(alpha = ring.alpha * fade),
                    radius = radius,
                    center = center,
                    style = Stroke(width = ring.widthDp * dp * (0.6f + 0.4f * fade))
                )
            }
            if (age < POP_GLOW_MS) {
                val glow = (1f - age / POP_GLOW_MS) * 0.8f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(PopLight.copy(alpha = glow), PopLight.copy(alpha = 0f)),
                        center = center,
                        radius = POP_GLOW_DP * dp
                    ),
                    radius = POP_GLOW_DP * dp,
                    center = center
                )
            }
        }
    }
}
