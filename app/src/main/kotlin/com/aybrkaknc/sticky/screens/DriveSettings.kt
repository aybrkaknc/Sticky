package com.aybrkaknc.sticky.screens

import com.aybrkaknc.sticky.ui.components.DialogButton
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Refresh
import com.aybrkaknc.sticky.ui.components.StickyProgress
import android.graphics.BitmapFactory
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import com.aybrkaknc.sticky.Database
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.aybrkaknc.sticky.ui.components.StickyDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.aybrkaknc.sticky.ui.components.StickyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.drive.DriveAuth
import com.aybrkaknc.sticky.drive.DriveBackup
import com.aybrkaknc.sticky.drive.DrivePreferences
import com.aybrkaknc.sticky.drive.DriveScheduler
import com.aybrkaknc.sticky.drive.RemotePack
import com.aybrkaknc.sticky.stickers.BackupRepository
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.SettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsDivider
import com.aybrkaknc.sticky.ui.components.StickyButton
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Phone
import androidx.compose.ui.unit.sp
import com.aybrkaknc.sticky.ui.components.SwitchSettingsEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Suppress("LongMethod")
@Composable
fun DriveSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!DriveAuth.isAvailable(context)) return

    val scope = rememberCoroutineScope()
    val sync by DriveBackup.state.collectAsState()
    var showRestore by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    fun markConnected() {
        // Daily backup starts switched on the first time; a later choice by the user is kept.
        val auto = if (DrivePreferences.contains("autoBackup")) DrivePreferences.autoBackup else true
        DrivePreferences.autoBackup = auto
        DrivePreferences.connected = true
        DriveScheduler.update(context, connected = true, autoBackup = auto)
    }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        runCatching { DriveAuth.resultFromIntent(context, result.data) }
            .onSuccess { if (it.accessToken != null) markConnected() else toast(context.getString(R.string.drive_signin_failed)) }
            .onFailure { toast(context.getString(R.string.drive_signin_failed)) }
    }

    fun connect() {
        scope.launch {
            runCatching { DriveAuth.authorize(context) }
                .onSuccess { authorization ->
                    val pending = authorization.pendingIntent
                    if (authorization.hasResolution() && pending != null) {
                        authLauncher.launch(IntentSenderRequest.Builder(pending).build())
                    } else markConnected()
                }
                .onFailure { toast(context.getString(R.string.drive_signin_failed)) }
        }
    }

    fun backupNow() {
        scope.launch {
            try {
                val token = DriveAuth.silentToken(context)
                if (token == null) {
                    toast(context.getString(R.string.drive_reauthorize))
                    DrivePreferences.connected = false
                    DriveScheduler.update(context, connected = false)
                    return@launch
                }
                DriveBackup.syncAll(context, token)
                toast(context.getString(R.string.drive_backup_done))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                toast(driveError(context, e))
            }
        }
    }

    Column(modifier) {
        if (!DrivePreferences.connected) {
            SettingsEntry(
                title = stringResource(R.string.drive_connect),
                description = stringResource(R.string.drive_connect_description),
                icon = Icons.Filled.AccountCircle,
                onClick = ::connect
            )
        } else {
            val failed = DrivePreferences.lastError.isNotEmpty()
            SettingsEntry(
                title = stringResource(R.string.drive_connected_title),
                description = when {
                    sync.running -> stringResource(R.string.drive_backup_progress, sync.done, sync.total)
                    failed -> stringResource(R.string.drive_backup_failed, DrivePreferences.lastError)
                    DrivePreferences.lastSync == 0L -> stringResource(R.string.drive_never)
                    else -> stringResource(
                        R.string.drive_last_sync,
                        DateFormat.getDateTimeInstance().format(Date(DrivePreferences.lastSync))
                    )
                },
                icon = if (failed) Icons.Filled.Warning else Icons.Filled.CheckCircle
            )
            if (sync.running) {
                val progress: (() -> Float)? = if (sync.total > 0) ({ (sync.done + sync.fraction) / sync.total }) else null
                StickyProgress(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            ) {
                StickyButton(
                    text = stringResource(R.string.drive_backup_now),
                    onClick = ::backupNow,
                    enabled = !sync.running,
                    compact = true,
                    fontSize = 11.sp,
                    horizontalPadding = 4.dp,
                    modifier = Modifier.weight(1f)
                )
                StickyButton(
                    text = stringResource(R.string.drive_restore),
                    onClick = { showRestore = true },
                    secondary = true,
                    compact = true,
                    fontSize = 11.sp,
                    horizontalPadding = 4.dp,
                    modifier = Modifier.weight(1f)
                )
            }
            SettingsDivider()
            SwitchSettingsEntry(
                title = stringResource(R.string.drive_auto),
                description = stringResource(R.string.drive_auto_description),
                icon = Icons.Filled.DateRange,
                state = DrivePreferences.autoBackup,
                setState = {
                    DrivePreferences.autoBackup = it
                    DriveScheduler.update(context, autoBackup = it)
                }
            )
            SettingsDivider()
            SwitchSettingsEntry(
                title = stringResource(R.string.drive_mobile_data),
                description = stringResource(R.string.drive_mobile_data_description),
                icon = Icons.Filled.Phone,
                state = DrivePreferences.useMobileData,
                setState = {
                    DrivePreferences.useMobileData = it
                    DriveScheduler.update(context, useMobileData = it)
                },
                enabled = DrivePreferences.autoBackup
            )
            SettingsDivider()
            SettingsEntry(
                title = stringResource(R.string.drive_disconnect),
                icon = Icons.Filled.Close,
                color = MaterialTheme.colorScheme.error,
                onClick = { confirmDisconnect = true }
            )
        }

        if (confirmDisconnect) ConfirmationDialog(
            icon = Icons.Filled.Warning,
            danger = true,
            title = stringResource(R.string.drive_disconnect_title),
            question = stringResource(R.string.drive_disconnect_question),
            onDismiss = { confirmed ->
                confirmDisconnect = false
                if (confirmed) {
                    DrivePreferences.connected = false
                    DriveScheduler.update(context, connected = false)
                }
            }
        )

        if (showRestore) DriveRestoreDialog(onDismiss = { showRestore = false })
    }
}

@Suppress("LongMethod")
@Composable
private fun DriveRestoreDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var packs by remember { mutableStateOf<List<RemotePack>?>(null) }
    var token by remember { mutableStateOf<String?>(null) }
    var onDevice by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var restoring by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDelete by remember { mutableStateOf<RemotePack?>(null) }
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    LaunchedEffect(Unit) {
        try {
            val accessToken = DriveAuth.silentToken(context)
            token = accessToken
            if (accessToken == null) toast(context.getString(R.string.drive_reauthorize))
            val remote = if (accessToken == null) emptyList() else DriveBackup.listRemote(accessToken)
            onDevice = withContext(Dispatchers.IO) { Database.getPacksBlocking().map { it.pack.uuid }.toSet() }
            selected = remote.map { it.uuid }.filter { it !in onDevice }.toSet()
            packs = remote
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            toast(driveError(context, e))
            packs = emptyList()
        }
    }

    fun restoreSelected() {
        val accessToken = token ?: return
        val chosen = packs.orEmpty().filter { it.uuid in selected && it.uuid !in onDevice }
        if (chosen.isEmpty() || restoring.isNotEmpty()) return
        scope.launch {
            var added = 0
            chosen.forEach { remote ->
                restoring = restoring + remote.uuid
                try {
                    val count = DriveBackup.restore(context, accessToken, remote)
                    if (count > 0) {
                        added += count
                        onDevice = onDevice + remote.uuid
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    toast(driveError(context, e))
                }
                restoring = restoring - remote.uuid
                selected = selected - remote.uuid
            }
            toast(
                if (added > 0) context.getString(R.string.drive_restore_done, added)
                else context.getString(R.string.drive_restore_skipped)
            )
        }
    }

    val pickable = selected.count { it !in onDevice }
    StickyDialog(
        onDismissRequest = { if (restoring.isEmpty()) onDismiss() },
        title = stringResource(R.string.drive_restore),
        badge = Icons.Filled.Refresh,
        text = {
            val list = packs
            when {
                list == null -> CircularProgressIndicator()
                list.isEmpty() -> Text(text = stringResource(R.string.drive_restore_empty))
                else -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.drive_found_count, list.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        StickyTextButton(onClick = { selected = list.map { it.uuid }.filter { it !in onDevice }.toSet() }) {
                            Text(text = stringResource(R.string.drive_select_new))
                        }
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(list, key = { it.folder.id }) { remote ->
                            RemotePackRow(
                                remote = remote,
                                token = token,
                                checked = remote.uuid in selected,
                                onDevice = remote.uuid in onDevice,
                                busy = remote.uuid in restoring,
                                onToggle = {
                                    selected = if (remote.uuid in selected) selected - remote.uuid else selected + remote.uuid
                                },
                                onDelete = { pendingDelete = remote }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            DialogButton(text = stringResource(R.string.drive_restore_selected, pickable), enabled = pickable > 0 && restoring.isEmpty(), onClick = ::restoreSelected)
        },
        dismissButton = {
            DialogButton(text = stringResource(R.string.cancel), secondary = true, enabled = restoring.isEmpty(), onClick = onDismiss)
        }
    )

    pendingDelete?.let { remote ->
        StickyDialog(
            onDismissRequest = { pendingDelete = null },
            title = stringResource(R.string.drive_delete_title),
            badge = Icons.Filled.Delete,
            danger = true,
            text = { Text(text = stringResource(R.string.drive_delete_message, remote.name)) },
            confirmButton = {
                DialogButton(text = stringResource(R.string.drive_delete), danger = true, onClick = {
                    val accessToken = token
                    pendingDelete = null
                    if (accessToken == null) return@DialogButton
                    scope.launch {
                        runCatching { DriveBackup.trashRemote(accessToken, remote) }
                            .onSuccess {
                                packs = packs?.filterNot { it.folder.id == remote.folder.id }
                                selected = selected - remote.uuid
                            }
                            .onFailure { toast(driveError(context, it)) }
                    }
                })
            },
            dismissButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { pendingDelete = null }) }
        )
    }
}

@Composable
private fun RemotePackRow(
    remote: RemotePack,
    token: String?,
    checked: Boolean,
    onDevice: Boolean,
    busy: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var preview by remember(remote.previewId) { mutableStateOf<ImageBitmap?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(remote.previewId, token) {
        val id = remote.previewId ?: return@LaunchedEffect
        val accessToken = token ?: return@LaunchedEffect
        preview = runCatching {
            withContext(Dispatchers.IO) {
                val bytes = DriveBackup.download(accessToken, id)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = PREVIEW_SAMPLE })
                    ?.asImageBitmap()
            }
        }.getOrNull()
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked && !onDevice) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
            .clickable(enabled = !onDevice && !busy, onClick = onToggle)
            .padding(start = 4.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            else Checkbox(checked = checked || onDevice, enabled = !onDevice, onCheckedChange = { onToggle() })
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            preview?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize().padding(3.dp)) }
        }
        Column(modifier = Modifier.weight(1f)) {
            val isLibrary = remote.uuid == BackupRepository.LIBRARY_UUID
            Text(
                text = if (isLibrary) stringResource(R.string.library_name) else remote.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (onDevice) 0.6f else 1f)
            )
            Text(
                text = if (onDevice) stringResource(R.string.drive_on_device) else listOfNotNull(
                    if (isLibrary) stringResource(R.string.library_loose) else pluralStringResource(R.plurals.drive_sticker_count, remote.stickerCount, remote.stickerCount),
                    remote.zipSize.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) },
                    remote.modified.takeIf { it > 0 }?.let {
                        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString()
                    }
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
            }
            StickyDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}

private const val PREVIEW_SAMPLE = 4

/** A short message for a failed Drive call; a lost connection gets its own plain wording. */
private fun driveError(context: android.content.Context, error: Throwable): String =
    if (error is java.io.IOException && error !is javax.net.ssl.SSLException && error.message?.startsWith("Drive HTTP") != true) {
        context.getString(R.string.drive_network_error)
    } else context.getString(R.string.drive_backup_failed, error.message.orEmpty())
