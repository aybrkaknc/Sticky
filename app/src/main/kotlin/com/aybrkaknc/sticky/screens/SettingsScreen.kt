package com.aybrkaknc.sticky.screens

import com.aybrkaknc.sticky.ui.components.DialogButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import com.aybrkaknc.sticky.ui.components.StickyTextField
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.padding
import com.aybrkaknc.sticky.ui.components.StickyDialog
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.aybrkaknc.sticky.stickers.animated.VideoSource
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.util.AppLog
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.style.TextAlign
import com.aybrkaknc.sticky.drive.DriveAuth
import com.aybrkaknc.sticky.ui.components.ChipsSettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsDivider
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.util.Language
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.preferences.ThemePreferences
import com.aybrkaknc.sticky.stickers.BackupRepository
import com.aybrkaknc.sticky.stickers.BackupRepository.backup
import com.aybrkaknc.sticky.stickers.BackupRepository.restore
import com.aybrkaknc.sticky.ui.components.SettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsGroup
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.LanguageManager
import com.aybrkaknc.sticky.util.findActivity

private const val SOURCE_URL = "https://github.com/aybrkaknc/Sticky"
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
    var showLog by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var confirmDrafts by remember { mutableStateOf(false) }
    val draftFolder = remember { File(context.filesDir, "drafts") }
    var drafts by remember { mutableIntStateOf(draftFolder.list()?.size ?: 0) }
    var ytdlp by remember { mutableStateOf<String?>(null) }
    var updating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { ytdlp = VideoSource.version(context) }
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
        SettingsGroup(title = stringResource(R.string.backup)) {
            if (DriveAuth.isAvailable(context)) {
                DriveSettings()
                SettingsDivider()
            }
            Text(
                text = stringResource(R.string.file_backup_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 6.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
            ) {
                StickyButton(
                    text = stringResource(R.string.save),
                    onClick = { createDocument.launch("sticky-${System.currentTimeMillis()}.zip") },
                    secondary = true,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                StickyButton(
                    text = stringResource(R.string.file_backup_restore),
                    onClick = { confirmRestore = true },
                    secondary = true,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        SettingsGroup(title = stringResource(R.string.settings_general)) {
            ChipsSettingsEntry(
                title = stringResource(R.string.language),
                icon = Icons.Filled.Place,
                selected = LanguageManager.current(context),
                values = Language.entries,
                label = { stringResource(it.nameRes) },
                onSelect = { language -> context.findActivity()?.let { LanguageManager.set(it, language) } }
            )
            SettingsDivider()
            ChipsSettingsEntry(
                title = stringResource(R.string.theme),
                icon = Icons.Filled.Star,
                selected = ThemePreferences.theme,
                values = ThemePreferences.Theme.entries,
                label = { it.displayName() },
                onSelect = { ThemePreferences.theme = it }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.default_author),
                description = PackPreferences.lastPublisher.ifBlank { stringResource(R.string.default_author_empty) },
                icon = Icons.Filled.Person,
                onClick = { showAuthor = true }
            )
        }
        SettingsGroup(title = stringResource(R.string.settings_tools)) {
            SettingsEntry(
                title = stringResource(R.string.ytdlp_group),
                description = stringResource(if (updating) R.string.ytdlp_updating else R.string.ytdlp_description, ytdlp ?: "-"),
                icon = Icons.Filled.Refresh,
                enabled = !updating,
                onClick = {
                    updating = true
                    scope.launch {
                        runCatching { VideoSource.update(context) }
                            .onSuccess { ytdlp = it; toast(context.getString(R.string.ytdlp_updated)) }
                            .onFailure { toast(context.getString(R.string.ytdlp_failed)) }
                        updating = false
                    }
                }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.drafts_clear),
                description = stringResource(R.string.drafts_count_description, drafts),
                icon = Icons.Filled.Edit,
                enabled = drafts > 0,
                onClick = { confirmDrafts = true }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.cache_clear),
                description = stringResource(R.string.cache_clear_description, Formatter.formatShortFileSize(context, cacheBytes)),
                icon = Icons.Filled.Delete,
                enabled = cacheBytes > 0,
                onClick = {
                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                    cacheBytes = context.cacheSize()
                    toast(context.getString(R.string.cache_cleared))
                }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.log_title),
                description = stringResource(R.string.log_description),
                icon = Icons.Filled.List,
                onClick = { showLog = true }
            )
        }
        SettingsGroup(title = stringResource(R.string.about)) {
            SettingsEntry(
                title = stringResource(R.string.about_privacy),
                description = stringResource(R.string.about_privacy_description),
                icon = Icons.Filled.Lock,
                onClick = { showPrivacy = true }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.about_licenses),
                description = stringResource(R.string.about_licenses_description),
                icon = Icons.Filled.Info,
                onClick = { showLicenses = true }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.about_source),
                description = SOURCE_URL.removePrefix("https://"),
                icon = Icons.Filled.Share,
                onClick = { uriHandler.openUri(SOURCE_URL) }
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.about_report),
                description = stringResource(R.string.about_report_description),
                icon = Icons.Filled.Warning,
                onClick = { uriHandler.openUri("$SOURCE_URL/issues") }
            )
        }
        Text(
            text = stringResource(R.string.about_footer, version),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("version", version))
                    toast(context.getString(R.string.about_version_copied))
                }
                .padding(bottom = 24.dp, top = 4.dp)
        )
    }

    if (confirmDrafts) ConfirmationDialog(
        icon = Icons.Filled.Delete,
        danger = true,
        title = stringResource(R.string.drafts_clear_title),
        question = stringResource(R.string.drafts_clear_question),
        onDismiss = { confirmed ->
            confirmDrafts = false
            if (confirmed) {
                draftFolder.deleteRecursively()
                drafts = 0
                toast(context.getString(R.string.drafts_cleared))
            }
        }
    )
    if (showLicenses) StickyDialog(
        onDismissRequest = { showLicenses = false },
        title = stringResource(R.string.about_licenses_title),
        badge = Icons.Filled.Info,
        text = { Text(text = stringResource(R.string.about_licenses_full)) },
        confirmButton = { DialogButton(text = stringResource(R.string.ok_button), onClick = { showLicenses = false }) },
        dismissButton = {
            DialogButton(text = stringResource(R.string.about_licenses_open), secondary = true, onClick = { uriHandler.openUri(LICENSE_URL) })
        }
    )
    if (confirmRestore) ConfirmationDialog(
        icon = Icons.Filled.Refresh,
        title = stringResource(R.string.backup_restore_title),
        question = stringResource(R.string.backup_restore_question),
        onDismiss = { confirmed ->
            confirmRestore = false
            if (confirmed) picker.launch(arrayOf(BackupRepository.MIME_TYPE))
        }
    )
    if (showPrivacy) StickyDialog(
        onDismissRequest = { showPrivacy = false },
        title = stringResource(R.string.about_privacy_title),
        badge = Icons.Filled.Info,
        text = { Text(text = stringResource(R.string.about_privacy_full)) },
        confirmButton = { DialogButton(text = stringResource(R.string.ok_button), onClick = { showPrivacy = false }) }
    )
    if (showLog) {
        var log by remember { mutableStateOf(AppLog.read()) }
        StickyDialog(
            onDismissRequest = { showLog = false },
            title = stringResource(R.string.log_title),
            badge = Icons.Filled.Info,
            text = {
                Text(
                    text = log.ifBlank { stringResource(R.string.log_empty) },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState(Int.MAX_VALUE))
                )
            },
            dismissButton = {
                DialogButton(text = stringResource(R.string.log_copy), secondary = true, enabled = log.isNotBlank(), onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("log", log))
                    toast(context.getString(R.string.log_copied))
                })
                DialogButton(text = stringResource(R.string.log_clear), secondary = true, enabled = log.isNotBlank(), onClick = {
                    AppLog.clear()
                    log = ""
                })
            },
            confirmButton = { DialogButton(text = stringResource(R.string.log_close), onClick = { showLog = false }) }
        )
    }
    if (showAuthor) {
        var author by remember { mutableStateOf(PackPreferences.lastPublisher) }
        StickyDialog(
            onDismissRequest = { showAuthor = false },
            title = stringResource(R.string.default_author),
            badge = Icons.Filled.Edit,
            text = {
                Column {
                    Text(text = stringResource(R.string.default_author_description))
                    StickyTextField(
                        label = "",
                        value = author,
                        onValueChange = { author = it },
                        maxLength = MAX_AUTHOR,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            },
            confirmButton = {
                DialogButton(text = stringResource(R.string.save), onClick = {
                    PackPreferences.lastPublisher = author.trim()
                    showAuthor = false
                })
            },
            dismissButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { showAuthor = false }) }
        )
    }
}

private const val MAX_AUTHOR = 128

private fun Context.cacheSize(): Long = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
