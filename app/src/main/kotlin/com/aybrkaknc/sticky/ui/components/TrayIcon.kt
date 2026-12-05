package com.aybrkaknc.sticky.ui.components

import com.bumptech.glide.integration.compose.CrossFade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage

/** A pack icon of any pixel size or aspect ratio, always shown whole inside a rounded square of [size]. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun TrayIcon(model: Any?, size: Dp, modifier: Modifier = Modifier) = Box(
    modifier = modifier
        .size(size)
        .clip(RoundedCornerShape(size / 4))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
) {
    GlideImage(
        model = model,
        contentDescription = null,
        transition = CrossFade,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(size / 16)
    )
}
