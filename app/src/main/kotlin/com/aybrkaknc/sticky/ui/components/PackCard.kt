package com.aybrkaknc.sticky.ui.components

import com.bumptech.glide.integration.compose.CrossFade
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

private const val MAX_TILES = 4
private val FAN_ANGLES = floatArrayOf(-6f, 4f, -3f, 6f)
private val TILE = 42.dp
private val TILE_OVERLAP = 10.dp

/** A pack on the home screen: tilted tray icon, sticker-style name, publisher and a fan of its first stickers. */
@OptIn(ExperimentalGlideComposeApi::class, ExperimentalFoundationApi::class)
@Composable
fun PackCard(
    pack: StickerPackWithStickers,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val context = LocalContext.current
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val edge = if (light) StickyKit.ink else StickyKit.Amber
    val total = pack.stickers.size
    val shown = if (total > MAX_TILES) MAX_TILES - 1 else total

    StickyCard(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth(),
        contentModifier = Modifier.fillMaxWidth(),
        fill = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            TrayIcon(
                model = context.resolveStickerImage(pack.pack.trayImageFile),
                size = 52.dp,
                modifier = Modifier.rotate(-6f)
            )
            Column(modifier = Modifier.weight(1f)) {
                StickerTitle(
                    title = pack.pack.name.uppercase(),
                    style = StickyType.B2,
                    strokeWidth = 5.dp,
                    shadowOffset = 3.dp
                )
                Text(
                    text = pack.pack.publisher,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (total == 0) EmptyFan(light = light) else Row(horizontalArrangement = Arrangement.spacedBy(-TILE_OVERLAP)) {
                for (index in 0 until shown) {
                    val sticker = pack.stickers[index]
                    FanTile(index, edge) {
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
                if (total > MAX_TILES) FanTile(shown, edge, fill = StickyKit.Amber) {
                    Text(
                        text = "+${total - shown}",
                        style = StickyType.B3.copy(color = Color.Black),
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@Composable
private fun FanTile(
    index: Int,
    edge: Color,
    fill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(TILE)
            .rotate(FAN_ANGLES[index % FAN_ANGLES.size])
            .clip(shape)
            .background(fill)
            .border(2.5.dp, edge, shape),
        content = content
    )
}

/** A pack with no stickers: three dashed empty slots and a solid plus tile. */
@Composable
private fun EmptyFan(light: Boolean) {
    val dash = if (light) Color.Black.copy(alpha = 0.6f) else StickyKit.Amber.copy(alpha = 0.5f)
    val shade = if (light) Color.Black else StickyKit.DeepAmber
    val shadowStep = with(LocalDensity.current) { 4.dp.toPx() }
    val shape = RoundedCornerShape(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (index in 0 until 3) {
            Box(
                modifier = Modifier
                    .size(TILE)
                    .rotate(FAN_ANGLES[index])
                    .drawBehind {
                        drawRoundRect(
                            color = dash,
                            cornerRadius = CornerRadius(10.dp.toPx()),
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))
                            )
                        )
                    }
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(end = 4.dp, bottom = 4.dp)
                .size(TILE)
                .rotate(FAN_ANGLES[3])
                .drawBehind {
                    stepShadow(shade, shadowStep, 10.dp.toPx())
                }
                .background(StickyKit.Amber, shape)
                .border(2.5.dp, Color.Black, shape)
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null, tint = Color.Black)
        }
    }
}
