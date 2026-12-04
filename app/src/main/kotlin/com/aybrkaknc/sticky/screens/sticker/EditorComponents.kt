package com.aybrkaknc.sticky.screens.sticker

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R

/** Edge-to-edge square with a faint checkerboard, so transparent areas are visible on black. */
@Composable
fun CheckerSquare(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .drawBehind {
                val cell = 10.dp.toPx()
                drawRect(CheckerDark)
                var y = 0
                while (y * cell < size.height) {
                    var x = 0
                    while (x * cell < size.width) {
                        if ((x + y) % 2 == 0) drawRect(CheckerLight, Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            }
    ) { content() }
}

private val CheckerDark = Color(0xFF0D0D0F)
private val CheckerLight = Color(0xFF171719)

/** Sweeping light band over a dimmed canvas, shown while the background is being removed. */
@Composable
fun ScanOverlay(modifier: Modifier = Modifier, label: String = stringResource(R.string.removing_background)) {
    val scanColor = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "scan")
    val position by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "scanPosition"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
        label = "scanPulse"
    )
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.fillMaxSize().drawBehind {
            drawRect(Color.Black.copy(alpha = 0.35f))
            val band = size.height * 0.22f
            val center = size.height * position
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, scanColor.copy(alpha = 0.45f * pulse), Color.Transparent),
                    startY = center - band,
                    endY = center + band
                ),
                topLeft = Offset(0f, center - band),
                size = Size(size.width, band * 2)
            )
            drawLine(
                color = scanColor.copy(alpha = pulse),
                start = Offset(0f, center),
                end = Offset(size.width, center),
                strokeWidth = 2.dp.toPx()
            )
        }
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = pulse),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(bottom = 16.dp)
        )
    }
}

/** [version] must change whenever the bitmap pixels are edited in place. */
@Composable
fun BitmapView(bitmap: Bitmap, modifier: Modifier = Modifier, version: Int = 0) {
    val image = remember(bitmap, version) { bitmap.asImageBitmap() }
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxWidth().aspectRatio(1f)
    )
}
