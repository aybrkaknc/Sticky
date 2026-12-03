package com.aybrkaknc.sticky.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.CreateNewPackScreenDestination
import com.aybrkaknc.sticky.destinations.EditPackScreenDestination
import com.aybrkaknc.sticky.destinations.SettingsScreenDestination
import com.aybrkaknc.sticky.destinations.StickerPackScreenDestination
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.ui.components.AppBarAction
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.PackCard
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.navigateTo

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val packs by StickerRepository.packs.collectAsState()
    var menuPack by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            StickyTopBar(
                title = stringResource(R.string.app_label),
                actions = {
                    AppBarAction(
                        onClick = { navigator.navigateTo(SettingsScreenDestination) },
                        icon = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings) // for testing
                    )
                }
            )
        },
        bottomBar = {
            BottomActionBar(
                primaryLabel = stringResource(R.string.new_pack),
                onPrimary = { navigator.navigateTo(CreateNewPackScreenDestination) },
                primaryModifier = Modifier.testTag("homeFab")
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (packs.isEmpty()) Text(
                text = stringResource(R.string.home_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).padding(32.dp)
            ) else LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(packs, key = { it.pack.id }) {
                    Box {
                        PackCard(
                            pack = it,
                            onClick = { navigator.navigateTo(StickerPackScreenDestination(packId = it.pack.id)) },
                            onLongClick = { menuPack = it.pack.id }
                        )
                        DropdownMenu(expanded = menuPack == it.pack.id, onDismissRequest = { menuPack = null }) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.pack_edit_menu)) },
                                onClick = {
                                    menuPack = null
                                    navigator.navigateTo(EditPackScreenDestination(packId = it.pack.id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
