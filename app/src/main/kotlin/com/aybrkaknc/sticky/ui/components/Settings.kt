package com.aybrkaknc.sticky.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.ui.kit.StickyKit
import com.aybrkaknc.sticky.ui.kit.StickyType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
fun SettingsGroupText(
    title: String,
    modifier: Modifier = Modifier
) = StickerLabel(
    title = title,
    modifier = modifier
        .padding(start = 16.dp)
        .padding(horizontal = 16.dp)
)

@Composable
fun SettingsGroupSpacer(modifier: Modifier = Modifier) = Spacer(modifier = modifier.height(24.dp))

@Composable
fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) = Column(modifier = modifier) {
    SettingsGroupText(title = title)
    val edge = StickyKit.ink
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(StickyKit.Shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(StickyKit.TileBorder, edge, StickyKit.Shape),
        content = content
    )
    SettingsGroupSpacer()
}

@Composable
fun SettingsEntry(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
    color: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null
) {
    val animatedAlpha by animateFloatAsState(targetValue = if (enabled) 1f else 0.5f, label = "")

    ListItem(
        headlineContent = { Text(text = title, style = StickyType.B3, color = color) },
        supportingContent = description?.let { { Text(text = it) } },
        trailingContent = trailingContent,
        leadingContent = icon?.let {
            { Icon(it, contentDescription = null, tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color) }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .alpha(animatedAlpha)
            .clickable(enabled = enabled) { onClick?.let { it() } }
    )
}

@Composable
fun SwitchSettingsEntry(
    title: String,
    state: Boolean,
    setState: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null
) = SettingsEntry(
    icon = icon,
    modifier = modifier,
    title = title,
    description = description,
    onClick = { setState(!state) },
    enabled = enabled,
    trailingContent = {
        Box {
            Switch(
                checked = state,
                onCheckedChange = { setState(it) },
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
)

@Composable
inline fun <T> ValueSelectorSettingsEntry(
    title: String,
    selectedValue: T,
    values: ImmutableList<T>,
    crossinline onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    crossinline valueDisplayText: @Composable (T) -> String = { it.toString() },
    noinline trailingContent: (@Composable () -> Unit)? = null
) {
    var open by remember { mutableStateOf(false) }

    if (open) ValueSelectorDialog(
        onDismiss = { open = false },
        title = title,
        selectedValue = selectedValue,
        values = values,
        onValueSelected = onValueSelected,
        valueDisplayText = valueDisplayText
    )

    SettingsEntry(
        modifier = modifier,
        title = title,
        description = valueDisplayText(selectedValue),
        onClick = { open = true },
        enabled = enabled,
        trailingContent = trailingContent
    )
}

@Composable
inline fun <reified T : Enum<T>> EnumSelectorSettingsEntry(
    title: String,
    selectedValue: T,
    crossinline onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    crossinline valueDisplayText: @Composable (T) -> String = { it.name },
    noinline trailingContent: (@Composable () -> Unit)? = null
) = ValueSelectorSettingsEntry(
    modifier = modifier,
    title = title,
    selectedValue = selectedValue,
    values = enumValues<T>().toList().toImmutableList(),
    onValueSelected = onValueSelected,
    enabled = enabled,
    valueDisplayText = valueDisplayText,
    trailingContent = trailingContent
)

@Composable
fun SettingsDivider() = HorizontalDivider(thickness = 1.dp, color = StickyKit.ink)

/** A setting with a few choices, shown as chips right in the row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipsSettingsEntry(
    title: String,
    icon: ImageVector,
    selected: T,
    values: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) = ListItem(
    modifier = modifier,
    headlineContent = { Text(text = title, style = StickyType.B3) },
    supportingContent = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            values.forEach { value ->
                val chosen = value == selected
                Text(
                    text = label(value),
                    color = if (chosen) Color.Black else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clip(StickyKit.Shape)
                        .background(if (chosen) StickyKit.Amber else MaterialTheme.colorScheme.surface)
                        .border(StickyKit.TileBorder, StickyKit.ink, StickyKit.Shape)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    },
    leadingContent = { Icon(icon, contentDescription = null) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
)
