package com.aybrkaknc.sticky.screens.sticker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * Shown over the picture while the finger moves up or down to pick another value: every value of the tool with its
 * number, and the one that is selected highlighted. It goes away when the finger is lifted.
 */
@Composable
internal fun ParamMenuOverlay(vm: StickerEditorViewModel, modifier: Modifier = Modifier) {
    val params = vm.params
    if (!vm.paramMenu || params.size < 2) return
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            params.forEachIndexed { index, param ->
                val selected = index == vm.paramIndex
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White
                    Text(text = stringResource(param.label), style = MaterialTheme.typography.titleMedium, color = color)
                    Text(text = param.format(context, param.read(vm)), style = MaterialTheme.typography.titleMedium, color = color)
                }
            }
        }
    }
}
