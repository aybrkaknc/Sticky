package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** A dropdown menu row with a leading icon; every menu in the app uses this. */
@Composable
fun StickyMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) = DropdownMenuItem(
    text = { Text(text = text) },
    leadingIcon = { Icon(imageVector = icon, contentDescription = null) },
    onClick = onClick,
    modifier = modifier
)
