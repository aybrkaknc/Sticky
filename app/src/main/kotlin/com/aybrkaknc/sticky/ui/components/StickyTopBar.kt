package com.aybrkaknc.sticky.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.aybrkaknc.sticky.R

/**
 * The one top bar every app screen uses: back on the left, at most two actions and an optional overflow menu
 * on the right. Rarely used actions (delete, info) belong in [overflow].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickyTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = { NavigationAwareBack() },
    actions: @Composable RowScope.() -> Unit = {},
    overflow: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null
) = TopAppBar(
    title = { TopAppBarTitle(title = title) },
    navigationIcon = navigationIcon,
    actions = {
        actions()
        if (overflow != null) {
            var open by remember { mutableStateOf(false) }
            Box {
                AppBarAction(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = stringResource(R.string.more),
                    onClick = { open = true }
                )
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    overflow { open = false }
                }
            }
        }
    },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    modifier = modifier
)
