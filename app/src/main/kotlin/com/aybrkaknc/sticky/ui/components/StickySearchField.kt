package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.stepShadow

private val SearchShadow = 2.dp

/** Slim search box in the hard-shadow style: hint inside, magnifier on the left, clear button when it has text. */
@Composable
fun StickySearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    framed: Boolean = true
) {
    val step = with(LocalDensity.current) { SearchShadow.toPx() }
    val shade = StickyKit.shadow

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        // Unframed, the field is a plain row of a larger panel that draws the border and shadow itself.
        modifier = modifier
            .then(if (framed) Modifier.padding(end = SearchShadow, bottom = SearchShadow) else Modifier)
            .fillMaxWidth()
            .height(40.dp)
            .then(
                if (framed) Modifier
                    .drawBehind { stepShadow(shade, step, StickyKit.Radius.toPx()) }
                    .clip(StickyKit.Shape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape)
                else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            .padding(horizontal = 10.dp)
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp).clickable { onSearch() }.padding(5.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.cancel),
            modifier = Modifier
                .size(28.dp)
                .clickable { onValueChange("") }
                .padding(5.dp)
        )
    }
}
