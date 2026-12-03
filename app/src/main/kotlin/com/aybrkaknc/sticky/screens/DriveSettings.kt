package com.aybrkaknc.sticky.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.aybrkaknc.sticky.ui.components.SettingsEntry
import com.aybrkaknc.sticky.ui.components.SettingsGroup
import com.aybrkaknc.sticky.ui.components.SwitchSettingsEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Suppress("LongMethod")
@Composable
fun DriveSettingsGroup(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!DriveAuth.isAvailable(context)) return

    val scope = rememberCoroutineScope()
    val sync by DriveBackup.state.collectAsState()
    var showRestore by remember { mutableStateOf(false) }
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    fun markConnected() {
        DrivePreferences.connected = true
        DriveScheduler.update(context)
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
                    DriveScheduler.update(context)
                    return@launch
                }
                DriveBackup.syncAll(context, token)
                toast(context.getString(R.string.drive_backup_done))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                toast(context.getString(R.string.drive_backup_failed, e.message.orEmpty()))
            }
        }
    }

    SettingsGroup(title = stringResource(R.string.drive_title), modifier = modifier) {
        if (!DrivePreferences.connected) {
            SettingsEntry(
                title = stringResource(R.string.drive_connect),
                description = stringResource(R.string.drive_connect_description),
                onClick = ::connect
            )
            return@SettingsGroup
        }

        SettingsEntry(
            title = stringResource(R.string.drive_backup_now),
            description = when {
                sync.running -> stringResource(R.string.drive_backup_progress, sync.done, sync.total)
                DrivePreferences.lastError.isNotEmpty() ->
                    stringResource(R.string.drive_backup_failed, DrivePreferences.lastError)
                DrivePreferences.lastSync == 0L -> stringResource(R.string.drive_never)
                else -> stringResource(
                    R.string.drive_last_sync,
                    DateFormat.getDateTimeInstance().format(Date(DrivePreferences.lastSync))
                )
            },
            enabled = !sync.running,
            onClick = ::backupNow
        )
        if (sync.running && sync.total > 0) {
            LinearProgressIndicator(
                progress = { sync.done / sync.total.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
            )
        }
        SwitchSettingsEntry(
            title = stringResource(R.string.drive_auto),
            description = stringResource(R.string.drive_auto_description),
            state = DrivePreferences.autoBackup,
            setState = {
                DrivePreferences.autoBackup = it
                DriveScheduler.update(context)
            }
        )
        SwitchSettingsEntry(
            title = stringResource(R.string.drive_mobile_data),
            description = stringResource(R.string.drive_mobile_data_description),
            state = DrivePreferences.useMobileData,
            setState = {
                DrivePreferences.useMobileData = it
                DriveScheduler.update(context)
            },
            enabled = DrivePreferences.autoBackup
        )
        SettingsEntry(
            title = stringResource(R.string.drive_restore),
            description = stringResource(R.string.drive_restore_description),
            onClick = { showRestore = true }
        )
        SettingsEntry(
            title = stringResource(R.string.drive_disconnect),
            description = stringResource(R.string.drive_connected_description),
            onClick = {
                DrivePreferences.connected = false
                DriveScheduler.update(context)
            }
        )
    }

    if (showRestore) DriveRestoreDialog(onDismiss = { showRestore = false })
}

@Suppress("LongMethod")
@Composable
private fun DriveRestoreDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var packs by remember { mutableStateOf<List<RemotePack>?>(null) }
    var token by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<RemotePack?>(null) }
    val toast = { text: String -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    LaunchedEffect(Unit) {
        try {
            val accessToken = DriveAuth.silentToken(context)
            token = accessToken
            packs = if (accessToken == null) emptyList() else DriveBackup.listRemote(accessToken)
            if (accessToken == null) toast(context.getString(R.string.drive_reauthorize))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            toast(context.getString(R.string.drive_backup_failed, e.message.orEmpty()))
            packs = emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.drive_restore)) },
        text = {
            val list = packs
            when {
                list == null -> CircularProgressIndicator()
                list.isEmpty() -> Text(text = stringResource(R.string.drive_restore_empty))
                else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(list, key = { it.folder.id }) { remote ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = remote.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val accessToken = token ?: return@TextButton
                                scope.launch {
                                    try {
                                        val added = DriveBackup.restore(context, accessToken, remote)
                                        toast(
                                            if (added > 0) context.getString(R.string.drive_restore_done, added)
                                            else context.getString(R.string.drive_restore_skipped)
                                        )
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                                        toast(context.getString(R.string.drive_backup_failed, e.message.orEmpty()))
                                    }
                                }
                            }) { Text(text = stringResource(R.string.drive_restore)) }
                            TextButton(onClick = { pendingDelete = remote }) {
                                Text(text = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.back)) } }
    )

    pendingDelete?.let { remote ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(text = stringResource(R.string.drive_delete_title)) },
            text = { Text(text = stringResource(R.string.drive_delete_message, remote.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val accessToken = token
                    pendingDelete = null
                    if (accessToken == null) return@TextButton
                    scope.launch {
                        runCatching { DriveBackup.trashRemote(accessToken, remote) }
                            .onSuccess { packs = packs?.filterNot { it.folder.id == remote.folder.id } }
                            .onFailure { toast(context.getString(R.string.drive_backup_failed, it.message.orEmpty())) }
                    }
                }) { Text(text = stringResource(R.string.drive_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(text = stringResource(R.string.cancel)) } }
        )
    }
}
