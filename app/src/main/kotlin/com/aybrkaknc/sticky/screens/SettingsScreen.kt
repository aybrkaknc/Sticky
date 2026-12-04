package com.aybrkaknc.sticky.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.aybrkaknc.sticky.preferences.PackPreferences
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import java.io.File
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
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrNull().orEmpty()
    }
    var confirmRestore by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showAuthor by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableLongStateOf(context.cacheSize()) }
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupRepository.MIME_TYPE)
    ) {
        if (it == null) return@rememberLauncherForActivityResult

        BackupRepository.obtain {
            with(context) {
                backup(it, "Sticky")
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
        SettingsGroup(title = stringResource(R.string.appearance)) {
            EnumSelectorSettingsEntry(
                title = stringResource(R.string.language),
                selectedValue = LanguageManager.current(context),
                onValueSelected = { language ->
                    context.findActivity()?.let { LanguageManager.set(it, language) }
                },
                valueDisplayText = { stringResource(it.nameRes) }
            )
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
        SettingsGroup(title = stringResource(R.string.editor_title)) {
            SettingsEntry(
                title = stringResource(R.string.default_author),
                description = PackPreferences.lastPublisher.ifBlank { stringResource(R.string.default_author_empty) },
                onClick = { showAuthor = true }
            )
            SettingsEntry(
                title = stringResource(R.string.drafts_clear),
                description = stringResource(R.string.drafts_clear_description),
                onClick = {
                    File(context.filesDir, "drafts").deleteRecursively()
                    toast(context.getString(R.string.drafts_cleared))
                }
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
                onClick = { confirmRestore = true }
            )
        }
        SettingsGroup(title = stringResource(R.string.storage_title)) {
            SettingsEntry(
                title = stringResource(R.string.cache_clear),
                description = stringResource(R.string.cache_clear_description, Formatter.formatShortFileSize(context, cacheBytes)),
                enabled = cacheBytes > 0,
                onClick = {
                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                    cacheBytes = context.cacheSize()
                    toast(context.getString(R.string.cache_cleared))
                }
            )
        }
        SettingsGroup(title = stringResource(R.string.about)) {
            SettingsEntry(
                title = stringResource(R.string.about_version),
                description = version,
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("version", version))
                    toast(context.getString(R.string.about_version_copied))
                }
            )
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
                description = stringResource(R.string.about_privacy_description),
                onClick = { showPrivacy = true }
            )
            SettingsEntry(
                title = stringResource(R.string.about_report),
                description = stringResource(R.string.about_report_description),
                onClick = { uriHandler.openUri("$SOURCE_URL/issues") }
            )
        }
    }

    if (confirmRestore) ConfirmationDialog(
        title = stringResource(R.string.backup_restore_title),
        question = stringResource(R.string.backup_restore_question),
        onDismiss = { confirmed ->
            confirmRestore = false
            if (confirmed) picker.launch(arrayOf(BackupRepository.MIME_TYPE))
        }
    )
    if (showPrivacy) AlertDialog(
        onDismissRequest = { showPrivacy = false },
        title = { Text(text = stringResource(R.string.about_privacy_title)) },
        text = { Text(text = stringResource(R.string.about_privacy_full)) },
        confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(text = stringResource(R.string.ok_button)) } }
    )
    if (showAuthor) {
        var author by remember { mutableStateOf(PackPreferences.lastPublisher) }
        AlertDialog(
            onDismissRequest = { showAuthor = false },
            title = { Text(text = stringResource(R.string.default_author)) },
            text = {
                Column {
                    Text(text = stringResource(R.string.default_author_description))
                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it.take(MAX_AUTHOR) },
                        singleLine = true,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    PackPreferences.lastPublisher = author.trim()
                    showAuthor = false
                }) { Text(text = stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAuthor = false }) { Text(text = stringResource(R.string.cancel)) } }
        )
    }
}

private const val MAX_AUTHOR = 128

private fun Context.cacheSize(): Long = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
