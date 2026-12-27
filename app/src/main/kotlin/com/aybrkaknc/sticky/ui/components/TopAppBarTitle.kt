package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.pow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeJoin
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType

@Composable
fun TopAppBarTitle(
    title: String,
    modifier: Modifier = Modifier
) = Text(
    text = title,
    style = StickyType.B1,
    softWrap = false,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
)

/**
 * Home title as a die-cut sticker: amber fill, black outline and a hard themed shadow.
 * With [ripple], a tap sends a water wave from the tapped point across the letters and the star only.
 */
@Composable
fun StickerTitle(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = StickyType.B1,
    strokeWidth: Dp = 6.dp,
    shadowOffset: Dp = 4.dp,
    badge: Boolean = false,
    ripple: Boolean = false,
    maxLines: Int = 1
) {
    val waves = remember { TitleWaves() }
    val rowCoords = remember { CoordsHolder() }
    val glyphCoords = remember { CoordsHolder() }
    if (ripple) LaunchedEffect(waves.items.size) { waves.run() }
    val tapModifier = if (ripple) Modifier
        .onGloballyPositioned { rowCoords.value = it }
        .pointerInput(Unit) {
            detectTapGestures { tap ->
                rowCoords.value?.takeIf { it.isAttached }?.let { waves.add(it.localToWindow(tap)) }
            }
        } else Modifier
    val glyphWaves = if (ripple) Modifier
        .onGloballyPositioned { glyphCoords.value = it }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            waves.draw(this, glyphCoords.value, BlendMode.SrcAtop)
        } else Modifier

    val outline = Stroke(width = with(LocalDensity.current) { strokeWidth.toPx() }, join = StrokeJoin.Round)
    val shade = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color.Black else StickyKit.DeepAmber

    @Composable
    fun layer(color: Color, drawStyle: DrawStyle, modifier: Modifier = Modifier) = Text(
        text = title,
        style = style.copy(color = color, drawStyle = drawStyle),
        softWrap = maxLines > 1,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )

    val pad = strokeWidth / 2
    Row(modifier = modifier.then(tapModifier)) {
        Box(modifier = Modifier.padding(start = pad, top = pad, end = pad + shadowOffset, bottom = pad + shadowOffset)) {
            val decor = Modifier.clearAndSetSemantics { }
            layer(shade, outline, decor.offset(shadowOffset, shadowOffset))
            layer(shade, Fill, decor.offset(shadowOffset, shadowOffset))
            layer(Color.Black, outline, decor)
            layer(StickyKit.Amber, Fill, glyphWaves)
        }
        if (badge) StarBadge(
            shade = shade,
            waves = if (ripple) waves else null,
            modifier = Modifier.offset(x = (-14).dp, y = (-6).dp)
        )
    }
}

/** The app icon's four-point star as a small sticker, for the top corner of the home title. */
@Composable
private fun StarBadge(shade: Color, waves: TitleWaves?, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val stroke = with(density) { 2.5.dp.toPx() }
    val line = with(density) { 1.5.dp.toPx() }
    val step = with(density) { 3.dp.toPx() }
    val starCoords = remember { CoordsHolder() }
    Canvas(
        modifier = modifier
            .size(40.dp)
            .rotate(12f)
            .onGloballyPositioned { starCoords.value = it }
            .clearAndSetSemantics { }
    ) {
        val c = Offset(size.width / 2f - step / 2, size.height / 2f - step / 2)
        val outer = size.minDimension / 2f - stroke - step / 2
        val inner = outer * 0.4f
        val star = Path().apply {
            for (i in 0 until 8) {
                val r = if (i % 2 == 0) outer else inner
                val angle = Math.toRadians(i * 45.0 - 90.0)
                val p = Offset(c.x + (r * cos(angle)).toFloat(), c.y + (r * sin(angle)).toFloat())
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        translate(step, step) { drawPath(star, shade, style = Fill) }
        drawPath(star, StarFill, style = Fill)
        if (waves != null) clipPath(star) { waves.draw(this, starCoords.value, BlendMode.SrcOver) }
        drawPath(star, Color.Black, style = Stroke(width = line, join = StrokeJoin.Round))
    }
}

private val StarFill = Color(0xFFE8782A)

private class CoordsHolder {
    var value: LayoutCoordinates? = null
}

private class WaveTap(val window: Offset) {
    var startNs: Long = NOT_STARTED
}

private class WaveRing(val lagDp: Float, val widthDp: Float, val color: Color, val alpha: Float)

private const val NOT_STARTED = Long.MIN_VALUE
private const val WAVE_MS = 1500f
private const val WAVE_DP_PER_MS = 0.088f
private const val GLOW_MS = 380f
private const val GLOW_DP = 12f
private val WaveLight = Color(0xFFFFF3E6)
private val WaveDark = Color(0xFFB8561A)
private val WaveRings = listOf(
    WaveRing(0f, 7.8f, WaveLight, 1f),
    WaveRing(11.4f, 5.7f, WaveDark, 0.8f),
    WaveRing(21.8f, 4.1f, WaveLight, 0.65f),
    WaveRing(30.6f, 2.8f, WaveDark, 0.45f)
)

/** Taps on the home title and the frame-by-frame water rings they spawn. Taps live in window coordinates. */
@Stable
private class TitleWaves {
    val items = mutableStateListOf<WaveTap>()
    var frame by mutableLongStateOf(0L)

    fun add(window: Offset) {
        items.add(WaveTap(window))
    }

    /** Ticks once per frame until every wave has faded, then returns. */
    suspend fun run() {
        while (items.isNotEmpty()) {
            withFrameNanos { now ->
                frame = now
                items.forEach { if (it.startNs == NOT_STARTED) it.startNs = now }
                items.removeAll { now - it.startNs > (WAVE_MS * 1_000_000L).toLong() }
            }
        }
    }

    /** Draws every live wave around its tap point. [coords] is the layer being drawn, [blend] keeps it inside the glyphs. */
    fun draw(scope: DrawScope, coords: LayoutCoordinates?, blend: BlendMode) = with(scope) {
        val layer = coords?.takeIf { it.isAttached } ?: return@with
        val dp = 1.dp.toPx()
        val now = frame
        for (tap in items) {
            if (tap.startNs == NOT_STARTED) continue
            val age = (now - tap.startNs) / 1_000_000f
            if (age < 0f || age > WAVE_MS) continue
            val center = layer.windowToLocal(tap.window)
            val fade = (1f - age / WAVE_MS).pow(1.6f)
            val front = age * WAVE_DP_PER_MS * dp
            for (ring in WaveRings) {
                val radius = front - ring.lagDp * dp
                if (radius <= 0f) continue
                drawCircle(
                    color = ring.color.copy(alpha = ring.alpha * fade),
                    radius = radius,
                    center = center,
                    style = Stroke(width = ring.widthDp * dp * (0.6f + 0.4f * fade)),
                    blendMode = blend
                )
            }
            if (age < GLOW_MS) {
                val glow = (1f - age / GLOW_MS) * 0.75f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(WaveLight.copy(alpha = glow), WaveLight.copy(alpha = 0f)),
                        center = center,
                        radius = GLOW_DP * dp
                    ),
                    radius = GLOW_DP * dp,
                    center = center,
                    blendMode = blend
                )
            }
        }
    }
}

/** B2 heading: amber label with a hard border and offset shadow. */
@Composable
fun StickerLabel(
    title: String,
    modifier: Modifier = Modifier
) {
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val edge = if (light) StickyKit.ink else StickyKit.Amber
    val shade = if (light) StickyKit.shadow else StickyKit.DeepAmber
    val step = with(LocalDensity.current) { LABEL_SHADOW.toPx() }
    Box(modifier = modifier.padding(end = LABEL_SHADOW, bottom = LABEL_SHADOW)) {
        Text(
            text = title,
            style = StickyType.B2.copy(color = Color.Black),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .drawBehind { stepShadow(shade, step, StickyKit.Radius.toPx()) }
                .clip(StickyKit.Shape)
                .background(StickyKit.Amber)
                .border(StickyKit.Border, edge, StickyKit.Shape)
                .padding(horizontal = 10.dp, vertical = StickyKit.Border)
        )
    }
}

/** B3 heading: small amber square marker in front of the text. */
@Composable
fun StickerMark(
    title: String,
    modifier: Modifier = Modifier
) {
    val edge = StickyKit.ink
    val shade = StickyKit.shadow
    val step = with(LocalDensity.current) { 2.dp.toPx() }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(12.dp)
                .drawBehind { stepShadow(shade, step, StickyKit.SmallRadius.toPx()) }
                .clip(StickyKit.SmallShape)
                .background(StickyKit.Amber)
                .border(2.5.dp, edge, StickyKit.SmallShape)
        )
        Text(text = title, style = StickyType.B3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val LABEL_SHADOW = 4.dp
