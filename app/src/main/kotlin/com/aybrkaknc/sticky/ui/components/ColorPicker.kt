package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.godaddy.android.colorpicker.ClassicColorPicker
import com.godaddy.android.colorpicker.HsvColor
import com.aybrkaknc.sticky.R

private val PICKER_HEIGHT = 220.dp

private fun Color.toHsv(): HsvColor {
    val out = FloatArray(3)
    val color = toArgb()
    val r = color shr 16 and 0xFF
    val g = color shr 8 and 0xFF
    val b = color and 0xFF

    android.graphics.Color.RGBToHSV(r, g, b, out)
    val (h, s, v) = out
    return HsvColor(h, s, v, alpha)
}

@Composable
fun ColorPickerDialog(
    initialColor: Color,
    setColor: (Color) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null
) = StickyDialog(
    onDismissRequest = { onDismiss() },
    modifier = modifier,
    title = stringResource(R.string.color_picker),
    badge = Icons.Filled.Edit,
    text = {
        Column {
            text?.let { Text(text = it) }
            Spacer(modifier = Modifier.height(4.dp))
            ClassicColorPicker(
                modifier = Modifier.fillMaxWidth().height(PICKER_HEIGHT),
                color = initialColor.toHsv(),
                showAlphaBar = false,
                onColorChanged = { setColor(it.toColor()) }
            )
        }
    },
    confirmButton = {
        DialogButton(text = stringResource(R.string.ok_button), onClick = { onDismiss() })
    }
)

@Composable
fun ColorSelector(
    name: String,
    color: Color,
    setColor: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    var opened by remember { mutableStateOf(false) }

    ListItem(
        headlineContent = {
            Text(text = name)
        },
        trailingContent = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(color, CircleShape)
                    .border(1.dp, Color.Gray, CircleShape)
                    .then(modifier)
            )
        },
        modifier = Modifier.clickable { opened = true }
    )

    if (opened) ColorPickerDialog(initialColor = color, setColor = setColor, onDismiss = { opened = false })
}
