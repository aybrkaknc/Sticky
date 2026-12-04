package com.aybrkaknc.sticky.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.ui.kit.StickyType
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

private const val PREVIEW_COUNT = 5

/** A pack on the home screen: tray icon, name, counts and a strip of its first stickers. */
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

    StickyCard(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth(),
        contentModifier = Modifier.fillMaxWidth(),
        fill = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TrayIcon(model = context.resolveStickerImage(pack.pack.trayImageFile), size = 48.dp)
                Text(
                    text = pack.pack.name.uppercase(),
                    style = StickyType.B2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = Formatter.formatShortFileSize(context, pack.totalSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(PREVIEW_COUNT) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
                    ) {
                        pack.stickers.getOrNull(index)?.let {
                            val file = context.resolveStickerImage(it.imageFileName)
                            if (pack.pack.animatedStickerPack && isAnimatedWebp(file)) AnimatedWebpImage(
                                file = file,
                                side = 96,
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            ) else GlideImage(
                                model = file,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = pack.pack.publisher,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
