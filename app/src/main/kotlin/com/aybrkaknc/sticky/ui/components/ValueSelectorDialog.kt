package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aybrkaknc.sticky.ui.kit.StickyType
import kotlinx.collections.immutable.ImmutableList

@Composable
inline fun <T> ValueSelectorDialog(
    title: String,
    selectedValue: T,
    values: ImmutableList<T>,
    crossinline onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    crossinline valueDisplayText: @Composable (T) -> String = { it.toString() },
    noinline onDismiss: () -> Unit
) = Dialog(onDismissRequest = onDismiss) {
    StickyDialogFrame(modifier = modifier) {
        StickerTitle(title = title, style = StickyType.B2, strokeWidth = 5.dp, shadowOffset = 3.dp)

        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            values.forEach { value ->
                ListItem(
                    headlineContent = { Text(text = valueDisplayText(value)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        RadioButton(
                            selected = selectedValue == value,
                            onClick = {
                                onValueSelected(value)
                                onDismiss()
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onValueSelected(value)
                            onDismiss()
                        }
                )
            }
        }
    }
}
