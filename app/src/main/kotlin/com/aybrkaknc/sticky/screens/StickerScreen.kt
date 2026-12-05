package com.aybrkaknc.sticky.screens

import com.bumptech.glide.integration.compose.CrossFade
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.destinations.CreateNewStickerScreenDestination
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.StickyMenuItem
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.destinations.GifEditorScreenDestination
import com.aybrkaknc.sticky.stickers.animated.AnimatedWebpImage
import com.aybrkaknc.sticky.stickers.animated.GifSourceKind
import com.aybrkaknc.sticky.stickers.animated.isAnimatedWebp
import com.aybrkaknc.sticky.util.resolveStickerImage
import com.aybrkaknc.sticky.util.safeBack
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph

@OptIn(ExperimentalGlideComposeApi::class)
@Destination<RootGraph>
@Composable
fun StickerScreen(stickerId: Long) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    val sticker by Database.sticker(id = stickerId).collectAsState(initial = null)
    val animated = remember(sticker?.imageFileName) {
        sticker?.let { isAnimatedWebp(context.resolveStickerImage(it.imageFileName)) } == true
    }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) ConfirmationDialog(
        title = stringResource(R.string.delete_confirmation_title),
        question = pluralStringResource(id = R.plurals.delete_confirmation_description, count = 1),
        confirmButton = stringResource(R.string.delete),
        icon = Icons.Filled.Delete,
        danger = true,
        onDismiss = { confirmed ->
            confirmDelete = false
            if (confirmed) with(context) {
                sticker?.let { StickerRepository.deleteSticker(it) }
                navigator.safeBack()
            }
        }
    )

    Scaffold(
        topBar = {
            StickyTopBar(
                title = stringResource(R.string.sticker),
                overflow = { close ->
                    StickyMenuItem(
                        text = stringResource(R.string.delete),
                        icon = Icons.Filled.Delete,
                        onClick = {
                            close()
                            confirmDelete = true
                        }
                    )
                }
            )
        },
        bottomBar = {
            sticker?.let { actualSticker ->
                BottomActionBar(
                    primaryLabel = stringResource(R.string.sticker_edit),
                    onPrimary = {
                        if (animated) navigator.navigateTo(
                            GifEditorScreenDestination(
                                packId = actualSticker.packId,
                                kind = GifSourceKind.ANIMATED.name,
                                uris = android.net.Uri.fromFile(context.resolveStickerImage(actualSticker.imageFileName)).toString()
                            )
                        ) else navigator.navigateTo(
                            CreateNewStickerScreenDestination(
                                packId = actualSticker.packId,
                                sourceFile = actualSticker.imageFileName
                            )
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            sticker?.let { actualSticker ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val file = context.resolveStickerImage(actualSticker.imageFileName)
                    if (animated) AnimatedWebpImage(
                        file = file,
                        side = 384,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(24.dp)
                    ) else GlideImage(
                        model = file,
                        contentDescription = null,
                        transition = CrossFade,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(24.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoRow(
                            label = stringResource(R.string.sticker_size),
                            value = Formatter.formatShortFileSize(context, actualSticker.size)
                        )
                        InfoRow(label = stringResource(R.string.sticker_emojis), value = actualSticker.emojis.joinToString(" "))
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth()
) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    Text(text = value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
