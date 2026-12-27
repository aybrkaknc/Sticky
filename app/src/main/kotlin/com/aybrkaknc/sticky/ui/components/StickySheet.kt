package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit

/** Bottom sheet in the hard-edge style: rounded top corners, a border line along them and a small grab bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickySheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    fullHeight: Boolean = false,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = fullHeight),
    content: @Composable ColumnScope.() -> Unit
) {
    val edge = StickyKit.ink
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = StickyKit.Radius, topEnd = StickyKit.Radius),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                // The top border follows the rounded corners: a rounded outline, cut off where the arcs end.
                Box(
                    modifier = Modifier.fillMaxWidth().height(StickyKit.Radius).clipToBounds().drawBehind {
                        val stroke = StickyKit.Border.toPx()
                        drawRoundRect(
                            color = edge,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height * 2),
                            cornerRadius = CornerRadius(StickyKit.Radius.toPx() - stroke / 2),
                            style = Stroke(stroke)
                        )
                    }
                )
                Box(modifier = Modifier.padding(top = 5.dp, bottom = 10.dp).width(36.dp).height(4.dp).background(edge, RoundedCornerShape(50)))
            }
        },
        content = content
    )
}
