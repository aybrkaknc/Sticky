package com.aybrkaknc.sticky.ui.components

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

/** Home title as a die-cut sticker: amber fill, black outline and a hard themed shadow. */
@Composable
fun StickerTitle(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = StickyType.B1,
    strokeWidth: Dp = 6.dp,
    shadowOffset: Dp = 4.dp,
    badge: Boolean = false
) {
    val outline = Stroke(width = with(LocalDensity.current) { strokeWidth.toPx() }, join = StrokeJoin.Round)
    val shade = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color.Black else StickyKit.DeepAmber

    @Composable
    fun layer(color: Color, drawStyle: DrawStyle, layerModifier: Modifier = Modifier) = Text(
        text = title,
        style = style.copy(color = color, drawStyle = drawStyle),
        softWrap = false,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = layerModifier
    )

    val pad = strokeWidth / 2
    Row(modifier = modifier) {
        Box(modifier = Modifier.padding(start = pad, top = pad, end = pad + shadowOffset, bottom = pad + shadowOffset)) {
            val decor = Modifier.clearAndSetSemantics { }
            layer(shade, outline, decor.offset(shadowOffset, shadowOffset))
            layer(shade, Fill, decor.offset(shadowOffset, shadowOffset))
            layer(Color.Black, outline, decor)
            layer(StickyKit.Amber, Fill)
        }
        if (badge) StarBadge(shade = shade, modifier = Modifier.offset(x = (-14).dp, y = (-6).dp))
    }
}

/** The app icon's four-point star as a small sticker, for the top corner of the home title. */
@Composable
private fun StarBadge(shade: Color, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val stroke = with(density) { 2.5.dp.toPx() }
    val step = with(density) { 3.dp.toPx() }
    Canvas(modifier = modifier.size(40.dp).rotate(12f).clearAndSetSemantics { }) {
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
        drawPath(star, Color.Black, style = Stroke(width = stroke, join = StrokeJoin.Round))
    }
}

private val StarFill = Color(0xFFE8782A)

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
                .drawBehind { stepShadow(shade, step) }
                .background(StickyKit.Amber)
                .border(StickyKit.Border, edge)
                .padding(horizontal = 10.dp)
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
                .drawBehind { stepShadow(shade, step) }
                .background(StickyKit.Amber)
                .border(2.5.dp, edge)
        )
        Text(text = title, style = StickyType.B3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val LABEL_SHADOW = 4.dp
