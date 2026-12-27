package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.models.Media
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

private const val PREVIEW_SIDE = 160

/** One library picture in a grid. [order] is its number in a selection, or null when it is not selected. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun MediaTile(
    media: Media,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    order: Int? = null
) {
    val context = LocalContext.current
    StickyCard(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().aspectRatio(1f),
        contentModifier = Modifier.fillMaxSize(),
        borderWidth = 2.dp,
        fill = Color.Black
    ) {
        val file = context.resolveStickerImage(media.fileName)
        if (media.animated) AnimatedWebpImage(file = file, side = PREVIEW_SIDE, modifier = Modifier.fillMaxSize().padding(8.dp))
        else GlideImage(model = file, contentDescription = media.name.ifBlank { null }, modifier = Modifier.fillMaxSize().padding(8.dp))

        if (media.name.isNotBlank()) Text(
            text = media.name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.7f))
        )
        if (order != null) {
            Box(Modifier.fillMaxSize().border(3.dp, StickyKit.Amber, StickyKit.Shape))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(6.dp).size(24.dp).background(StickyKit.Amber, CircleShape)
            ) {
                Text(text = "$order", style = MaterialTheme.typography.labelMedium, color = Color.Black)
            }
        }
    }
}
