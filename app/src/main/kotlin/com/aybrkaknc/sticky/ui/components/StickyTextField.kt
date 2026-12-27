package com.aybrkaknc.sticky.ui.components

import androidx.compose.ui.draw.clip
import com.aybrkaknc.sticky.ui.kit.stepShadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType

/** Single line text field in the hard-shadow style, with its [label] above it. */
@Composable
fun StickyTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    maxLength: Int? = null,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    keyboardOptions: KeyboardOptions? = null,
    keyboardActions: KeyboardActions? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val step = with(LocalDensity.current) { StickyKit.TileShadow.toPx() }
    val focusManager = LocalFocusManager.current
    val edge = StickyKit.ink
    val shade = StickyKit.shadow

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        val counter = maxLength != null && value.length > maxLength * COUNTER_FROM
        if (label.isNotEmpty() || counter) Row(verticalAlignment = Alignment.CenterVertically) {
            StickerMark(title = label, modifier = Modifier.weight(1f))
            if (counter) Text(
                text = "${value.length} / $maxLength",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(end = StickyKit.TileShadow, bottom = StickyKit.TileShadow)
                .fillMaxWidth()
                .drawBehind { stepShadow(shade, step, StickyKit.Radius.toPx()) }
                .clip(StickyKit.Shape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(StickyKit.TileBorder, edge, StickyKit.Shape)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder != null) Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(if (maxLength != null) it.take(maxLength) else it) },
                    singleLine = singleLine,
                    maxLines = maxLines,
                    keyboardOptions = keyboardOptions
                        ?: KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction),
                    keyboardActions = keyboardActions ?: KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }, onDone = {
                        focusManager.clearFocus()
                        onImeAction()
                    }),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
                )
            }
            trailing?.invoke()
        }
    }
}

private const val COUNTER_FROM = 0.75f
