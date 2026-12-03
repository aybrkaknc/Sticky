package com.aybrkaknc.sticky.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.NavRootDestination
import com.aybrkaknc.sticky.destinations.StickerPackScreenDestination
import com.aybrkaknc.sticky.stickers.PresetIcon
import com.aybrkaknc.sticky.stickers.StickerRepository
import com.aybrkaknc.sticky.stickers.render
import com.aybrkaknc.sticky.ui.components.PresetIconPreview
import com.aybrkaknc.sticky.ui.components.PresetIconSheet
import com.aybrkaknc.sticky.ui.components.StickyButton
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.util.uriSaver
import com.aybrkaknc.sticky.util.useAsInput
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import kotlinx.coroutines.launch

@Destination<RootGraph>
@Composable
fun CreateNewPackScreen() {
    val navigator = LocalNavigator.current

    var name by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf("") }
    var imageUri by rememberSaveable(stateSaver = uriSaver) { mutableStateOf(null) }
    var presetName by rememberSaveable { mutableStateOf<String?>(null) }

    PackEditorScreen(
        title = stringResource(R.string.new_pack),
        name = name,
        setName = { name = it },
        publisher = publisher,
        setPublisher = { publisher = it },
        imageUri = imageUri,
        setImageUri = { imageUri = it },
        preset = presetName?.let { PresetIcon.valueOf(it) },
        setPreset = { presetName = it?.name },
        onSave = {
            val tray = presetName?.let { PresetIcon.valueOf(it).render(this) }
                ?: imageUri?.useAsInput("image/*") { BitmapFactory.decodeStream(it) }
            if (tray != null) {
                val pack = StickerRepository.insertPack(name = name, publisher = publisher, trayImage = tray)
                if (pack != null) navigator.navigateTo(StickerPackScreenDestination(packId = pack.id)) {
                    popUpTo(NavRootDestination.route)
                }
            }
        }
    )
}

@Suppress("LongParameterList")
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun PackEditorScreen(
    title: String,
    name: String,
    setName: (String) -> Unit,
    publisher: String,
    setPublisher: (String) -> Unit,
    imageUri: Uri?,
    setImageUri: (Uri?) -> Unit,
    preset: PresetIcon?,
    setPreset: (PresetIcon?) -> Unit,
    onSave: suspend Context.() -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = {
            setImageUri(it)
            if (it != null) setPreset(null)
        }
    )
    val coroutineScope = rememberCoroutineScope()
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    var showPresets by remember { mutableStateOf(false) }
    if (showPresets) PresetIconSheet(
        onPick = {
            setPreset(it)
            setImageUri(null)
            showPresets = false
        },
        onDismiss = { showPresets = false }
    )

    Scaffold(
        topBar = { StickyTopBar(title = title) },
        bottomBar = {
            BottomActionBar(
                primaryLabel = stringResource(R.string.save),
                onPrimary = {
                    coroutineScope.launch {
                        if (name.isBlank() || publisher.isBlank()) return@launch snackbarHostState
                            .showSnackbar(context.getString(R.string.error_pack_empty_field))
                            .let { }
                        if (imageUri == null && preset == null) return@launch snackbarHostState
                            .showSnackbar(context.getString(R.string.error_pack_no_image))
                            .let { }

                        with(context) { onSave() }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier
    ) { paddingValues ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .size(112.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                    .clickable(onClick = pickImage)
            ) {
                when {
                    preset != null -> PresetIconPreview(icon = preset, size = 96.dp)
                    imageUri == null -> Text(
                        text = stringResource(R.string.choose_icon),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    else -> GlideImage(
                        model = imageUri,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(6.dp)
                    )
                }
            }

            StickyButton(
                text = stringResource(R.string.preset_pick),
                onClick = { showPresets = true },
                secondary = true,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            OutlinedTextField(
                value = name,
                onValueChange = { setName(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                maxLines = 1,
                placeholder = { Text(text = stringResource(R.string.pack_name_placeholder)) },
                label = { Text(text = stringResource(R.string.name)) }
            )

            OutlinedTextField(
                value = publisher,
                onValueChange = { setPublisher(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                maxLines = 1,
                label = { Text(text = stringResource(R.string.publisher)) }
            )
        }
    }
}
