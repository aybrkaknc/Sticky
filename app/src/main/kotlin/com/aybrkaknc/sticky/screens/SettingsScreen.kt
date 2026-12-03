package com.aybrkaknc.sticky.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.preferences.ThemePreferences
import com.aybrkaknc.sticky.stickers.BackupRepository
import com.aybrkaknc.sticky.stickers.BackupRepository.backup
import com.aybrkaknc.sticky.stickers.BackupRepository.restore
import com.aybrkaknc.sticky.ui.components.EnumSelectorSettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsGroup
import com.aybrkaknc.sticky.ui.components.SwitchSettingsEntry
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.LanguageManager
import com.aybrkaknc.sticky.util.findActivity
import com.aybrkaknc.sticky.util.isAtLeastAndroid12

private const val SOURCE_URL = "https://github.com/aybrkaknc/sticky"
private const val LICENSE_URL = "$SOURCE_URL/blob/master/LICENSE"

@Destination<RootGraph>
@Composable
fun SettingsScreen() = Scaffold(
    topBar = { StickyTopBar(title = stringResource(R.string.settings)) }
) { paddingValues ->
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupRepository.MIME_TYPE)
    ) {
        if (it == null) return@rememberLauncherForActivityResult

        BackupRepository.obtain {
            with(context) {
                backup(it, "sticky autobackup")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) {
        if (it == null) return@rememberLauncherForActivityResult

        BackupRepository.obtain {
            with(context) {
                restore(it)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .verticalScroll(rememberScrollState())
    ) {
        SettingsGroup(title = stringResource(R.string.language)) {
            EnumSelectorSettingsEntry(
                title = stringResource(R.string.language),
                selectedValue = LanguageManager.current(context),
                onValueSelected = { language ->
                    context.findActivity()?.let { LanguageManager.set(it, language) }
                },
                valueDisplayText = { stringResource(it.nameRes) }
            )
        }
        SettingsGroup(title = stringResource(R.string.appearance)) {
            EnumSelectorSettingsEntry(
                title = stringResource(R.string.theme),
                selectedValue = ThemePreferences.theme,
                onValueSelected = { ThemePreferences.theme = it },
                valueDisplayText = { it.displayName() }
            )
            if (isAtLeastAndroid12) SwitchSettingsEntry(
                title = stringResource(R.string.dynamic_theme),
                description = stringResource(R.string.dynamic_theme_description),
                state = ThemePreferences.isDynamic,
                setState = { ThemePreferences.isDynamic = it }
            )
        }
        DriveSettingsGroup()
        SettingsGroup(title = stringResource(R.string.backup)) {
            SettingsEntry(
                title = stringResource(R.string.backup_create),
                description = stringResource(R.string.backup_create_description),
                onClick = {
                    createDocument.launch("sticky-${System.currentTimeMillis()}.zip")
                }
            )
            SettingsEntry(
                title = stringResource(R.string.backup_restore),
                description = stringResource(R.string.backup_restore_description),
                onClick = {
                    picker.launch(arrayOf(BackupRepository.MIME_TYPE))
                }
            )
        }
        SettingsGroup(title = stringResource(R.string.about)) {
            SettingsEntry(title = stringResource(R.string.about_version), description = version)
            SettingsEntry(
                title = stringResource(R.string.about_license),
                description = stringResource(R.string.about_license_description),
                onClick = { uriHandler.openUri(LICENSE_URL) }
            )
            SettingsEntry(
                title = stringResource(R.string.about_source),
                description = SOURCE_URL.removePrefix("https://"),
                onClick = { uriHandler.openUri(SOURCE_URL) }
            )
            SettingsEntry(
                title = stringResource(R.string.about_privacy),
                description = stringResource(R.string.about_privacy_description)
            )
        }
    }
}
