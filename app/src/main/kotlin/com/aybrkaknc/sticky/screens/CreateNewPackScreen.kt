package com.aybrkaknc.sticky.screens

import androidx.compose.material.icons.filled.Warning
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import com.aybrkaknc.sticky.ui.components.StickyDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.ImeAction
import com.aybrkaknc.sticky.preferences.PackPreferences
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.ui.components.NavigationAwareBack
import com.aybrkaknc.sticky.util.safeBack
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import com.aybrkaknc.sticky.ui.kit.StickyKit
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.aybrkaknc.sticky.ui.components.StickySnackbarHost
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
import com.aybrkaknc.sticky.ui.components.StickyTextField
import com.aybrkaknc.sticky.ui.components.BottomActionBar
import com.aybrkaknc.sticky.ui.components.StickyTopBar
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.util.uriSaver
import com.aybrkaknc.sticky.util.useAsInput
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import java.io.File
import androidx.compose.ui.graphics.Color
import com.aybrkaknc.sticky.ui.components.StickyDialog
import com.aybrkaknc.sticky.ui.components.DialogButton
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import kotlinx.coroutines.launch

@Destination<RootGraph>
@Composable
fun CreateNewPackScreen() {
    val navigator = LocalNavigator.current

    var name by rememberSaveable { mutableStateOf("") }
    var publisher by rememberSaveable { mutableStateOf(PackPreferences.lastPublisher) }
    var imageUri by rememberSaveable(stateSaver = uriSaver) { mutableStateOf(null) }
    val firstPreset = PresetIcon.entries.first().name
    var presetName by rememberSaveable { mutableStateOf<String?>(firstPreset) }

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
        dirty = name.isNotBlank() || publisher != PackPreferences.lastPublisher || imageUri != null || presetName != firstPreset,
        focusName = true,
        onSave = {
            val tray = presetName?.let { PresetIcon.valueOf(it).render(this) }
                ?: imageUri?.useAsInput("image/*") { BitmapFactory.decodeStream(it) }
            val pack = tray?.let { StickerRepository.insertPack(name = name.trim(), publisher = publisher.trim(), trayImage = it) }
            if (pack != null) {
                PackPreferences.lastPublisher = publisher.trim()
                navigator.navigateTo(StickerPackScreenDestination(packId = pack.id)) {
                    popUpTo(NavRootDestination.route)
                }
            }
            pack != null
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
    onSave: suspend Context.() -> Boolean,
    dirty: Boolean,
    modifier: Modifier = Modifier,
    focusName: Boolean = false,
    packImages: List<File> = emptyList(),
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
    var iconMenu by remember { mutableStateOf(false) }
    var showPackImages by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val navigator = LocalNavigator.current
    val nameFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusName) runCatching { nameFocus.requestFocus() } }
    BackHandler(enabled = dirty && !saving) { confirmDiscard = true }
    if (confirmDiscard) ConfirmationDialog(
        icon = Icons.Filled.Warning,
        danger = true,
        title = stringResource(R.string.pack_discard_title),
        question = stringResource(R.string.discard_question),
        onDismiss = { confirmed ->
            confirmDiscard = false
            if (confirmed) navigator.safeBack()
        }
    )
    if (showPresets) PresetIconSheet(
        onPick = {
            setPreset(it)
            setImageUri(null)
            showPresets = false
        },
        onDismiss = { showPresets = false }
    )

    if (showPackImages) StickyDialog(
        onDismissRequest = { showPackImages = false },
        title = stringResource(R.string.icon_from_pack),
        badge = Icons.Filled.Edit,
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(packImages) { file ->
                    GlideImage(
                        model = file,
                        contentDescription = null,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(Color.Black)
                            .clickable {
                                setImageUri(Uri.fromFile(file))
                                setPreset(null)
                                showPackImages = false
                            }
                            .padding(4.dp)
                    )
                }
            }
        },
        confirmButton = { DialogButton(text = stringResource(R.string.cancel), secondary = true, onClick = { showPackImages = false }) }
    )

    Scaffold(
        topBar = {
            StickyTopBar(
                title = title,
                navigationIcon = { NavigationAwareBack(onClick = { next -> if (dirty && !saving) confirmDiscard = true else next() }) }
            )
        },
        bottomBar = {
            BottomActionBar(
                primaryLabel = stringResource(R.string.save),
                primaryEnabled = !saving,
                onPrimary = {
                    coroutineScope.launch {
                        if (name.isBlank() || publisher.isBlank()) return@launch snackbarHostState
                            .showSnackbar(context.getString(R.string.error_pack_empty_field))
                            .let { }
                        if (imageUri == null && preset == null) return@launch snackbarHostState
                            .showSnackbar(context.getString(R.string.error_pack_no_image))
                            .let { }

                        saving = true
                        val saved = runCatching { with(context) { onSave() } }.getOrDefault(false)
                        saving = false
                        if (!saved) snackbarHostState.showSnackbar(context.getString(R.string.error_pack_save_failed))
                    }
                }
            )
        },
        snackbarHost = { StickySnackbarHost(hostState = snackbarHostState) },
        modifier = modifier
    ) { paddingValues ->
        val edge = StickyKit.ink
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
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(StickyKit.TileBorder, edge, RoundedCornerShape(28.dp))
                    .clickable { iconMenu = true }
            ) {
                StickyDropdownMenu(expanded = iconMenu, onDismissRequest = { iconMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.choose_from_gallery)) },
                        onClick = {
                            iconMenu = false
                            pickImage()
                        }
                    )
                    if (packImages.isNotEmpty()) DropdownMenuItem(
                        text = { Text(stringResource(R.string.icon_from_pack)) },
                        onClick = {
                            iconMenu = false
                            showPackImages = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.preset_pick)) },
                        onClick = {
                            iconMenu = false
                            showPresets = true
                        }
                    )
                }
                when {
                    preset != null -> PresetIconPreview(icon = preset, size = 96.dp)
                    imageUri == null -> Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.choose_icon),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )

                    else -> GlideImage(
                        model = imageUri,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(6.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.pack_icon_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            StickyTextField(
                label = stringResource(R.string.name),
                value = name,
                onValueChange = setName,
                placeholder = stringResource(R.string.pack_name_placeholder),
                maxLength = MAX_PACK_TEXT,
                imeAction = ImeAction.Next,
                focusRequester = nameFocus
            )

            StickyTextField(
                label = stringResource(R.string.publisher),
                value = publisher,
                onValueChange = setPublisher,
                maxLength = MAX_PACK_TEXT,
                imeAction = ImeAction.Done
            )
        }
    }
}

/** WhatsApp rejects pack names and authors longer than this. */
private const val MAX_PACK_TEXT = 128
