package com.aybrkaknc.sticky.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.aybrkaknc.sticky.R

@Composable
fun ConfirmationDialog(
    title: String,
    question: String,
    onDismiss: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    confirmButton: String = stringResource(R.string.ok_button),
    dismissButton: String = stringResource(R.string.cancel),
    icon: ImageVector? = null,
    danger: Boolean = false
) = StickyDialog(
    onDismissRequest = { onDismiss(false) },
    title = title,
    text = { Text(text = question) },
    badge = icon,
    danger = danger,
    confirmButton = { DialogButton(text = confirmButton, danger = danger, onClick = { onDismiss(true) }) },
    dismissButton = { DialogButton(text = dismissButton, secondary = true, onClick = { onDismiss(false) }) },
    modifier = modifier
)
