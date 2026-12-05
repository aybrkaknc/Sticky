package com.aybrkaknc.sticky.ui.components

import com.aybrkaknc.sticky.ui.kit.stepShadow
import com.aybrkaknc.sticky.ui.kit.StickyKit
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.aybrkaknc.sticky.ui.kit.StickyType
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.PresetCategory
import com.aybrkaknc.sticky.stickers.PresetIcon

private const val INSET_RATIO = 0.22f

/** Same look as the saved tray image: an amber rounded square with the icon in dark ink. */
@Composable
fun PresetIconPreview(icon: PresetIcon, size: Dp, modifier: Modifier = Modifier) = Box(
    contentAlignment = androidx.compose.ui.Alignment.Center,
    modifier = modifier
        .size(size)
        .clip(RoundedCornerShape(size / 4))
        .background(Color(PresetIcon.BG_COLOR))
) {
    Image(
        painter = painterResource(icon.res),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(Color(PresetIcon.INK_COLOR)),
        modifier = Modifier.size(size * (1f - 2 * INSET_RATIO))
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PresetIconSheet(onPick: (PresetIcon) -> Unit, onDismiss: () -> Unit) {
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val step = with(androidx.compose.ui.platform.LocalDensity.current) { StickyKit.TileShadow.toPx() }
    StickySheet(onDismissRequest = onDismiss, fullHeight = true) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = stringResource(R.string.preset_title), style = StickyType.B2)
            PresetCategory.entries.forEach { category ->
                Text(
                    text = stringResource(category.titleRes()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PresetIcon.entries.filter { it.category == category }.forEach { icon ->
                        Box(
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                            modifier = Modifier
                                .padding(end = StickyKit.TileShadow, bottom = StickyKit.TileShadow)
                                .size(64.dp)
                                .drawBehind { stepShadow(shade, step) }
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(StickyKit.TileBorder, edge)
                                .clickable { onPick(icon) }
                        ) { PresetIconPreview(icon = icon, size = 44.dp) }
                    }
                }
            }
        }
    }
}

private fun PresetCategory.titleRes(): Int = when (this) {
    PresetCategory.ANIMALS -> R.string.preset_animals
    PresetCategory.FACES -> R.string.preset_faces
    PresetCategory.OBJECTS -> R.string.preset_objects
    PresetCategory.SYMBOLS -> R.string.preset_symbols
}
