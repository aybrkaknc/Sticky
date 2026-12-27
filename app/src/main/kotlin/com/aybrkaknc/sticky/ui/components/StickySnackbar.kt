package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Snackbar host that draws messages as a bordered panel with an amber stripe and an offset shadow. */
@Composable
fun StickySnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val step = with(LocalDensity.current) { StickyKit.Shadow.toPx() }
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp + StickyKit.Shadow, bottom = StickyKit.Shadow)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind { stepShadow(shade, step, StickyKit.Radius.toPx()) }
                    .clip(StickyKit.Shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(StickyKit.Border, edge, StickyKit.Shape)
            ) {
                Box(modifier = Modifier.width(10.dp).height(48.dp).background(StickyKit.Amber))
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
        }
    }
}
