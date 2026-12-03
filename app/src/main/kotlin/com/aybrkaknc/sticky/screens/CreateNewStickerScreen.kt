package com.aybrkaknc.sticky.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aybrkaknc.sticky.Database
import com.aybrkaknc.sticky.LocalNavigator
import com.aybrkaknc.sticky.R
import com.aybrkaknc.sticky.destinations.StickerPackScreenDestination
import com.aybrkaknc.sticky.destinations.StickerScreenDestination
import com.aybrkaknc.sticky.models.StickerPackWithStickers
import com.aybrkaknc.sticky.screens.sticker.EditorBottomBar
import com.aybrkaknc.sticky.screens.sticker.EditorCanvas
import com.aybrkaknc.sticky.screens.sticker.EditorSheet
import com.aybrkaknc.sticky.screens.sticker.EditorSheets
import com.aybrkaknc.sticky.screens.sticker.EditorTopBar
import com.aybrkaknc.sticky.screens.sticker.PreviewInfo
import com.aybrkaknc.sticky.screens.sticker.Source
import com.aybrkaknc.sticky.screens.sticker.StickerEditorViewModel
import com.aybrkaknc.sticky.screens.sticker.Tool
import com.aybrkaknc.sticky.screens.sticker.ToolBar
import com.aybrkaknc.sticky.screens.sticker.ToolExtras
import com.aybrkaknc.sticky.stickers.STICKER_MAX_BYTES
import com.aybrkaknc.sticky.stickers.background.BackgroundModel
import com.aybrkaknc.sticky.stickers.encodeWebp
import com.aybrkaknc.sticky.ui.components.ConfirmationDialog
import com.aybrkaknc.sticky.util.findActivity
import com.aybrkaknc.sticky.util.navigateTo
import com.aybrkaknc.sticky.util.safeBack
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import android.graphics.BitmapFactory
import com.aybrkaknc.sticky.util.resolveStickerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_STICKERS_PER_PACK = 30
private const val PREVIEW_DELAY_MS = 120L

/** The editor is a dark, image-first screen whatever the app theme is. */
private val EditorColors = darkColorScheme(
    primary = Color(0xFFFFB872),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF6A3C00),
    onPrimaryContainer = Color(0xFFFFDCBE),
    tertiary = Color(0xFFFFB782),
    onTertiary = Color(0xFF4F2500),
    background = Color.Black,
    onBackground = Color(0xFFEDEDEF),
    surface = Color(0xFF121214),
    onSurface = Color(0xFFEDEDEF),
    surfaceVariant = Color(0xFF2D2D31),
    onSurfaceVariant = Color(0xFF9A9AA3),
    surfaceContainerHigh = Color(0xFF1C1C1F),
    outline = Color(0xFF4A4A50),
    outlineVariant = Color(0xFF2D2D31)
)

@Suppress("ViewModelInjection", "LongMethod")
@Destination<RootGraph>
@Composable
fun CreateNewStickerScreen(packId: Long, sourceFile: String? = null) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val vm = viewModel<StickerEditorViewModel>()

    val pack by Database.pack(packId).collectAsState(initial = null)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.loadImage(context, uri) }
    }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val reapplyBackground = {
        if (BackgroundModel.isReady(context)) scope.launch {
            if (!vm.removeBackground(context)) snackbar.showSnackbar(context.getString(R.string.error_background_failed))
        } else vm.openTool(Tool.BACKGROUND)
    }

    LaunchedEffect(sourceFile) {
        if (sourceFile != null && vm.source == null) {
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(context.resolveStickerImage(sourceFile).path) }
                ?.let { vm.loadSticker(it) }
        }
    }

    LaunchedEffect(vm.source, vm.settings, vm.cutout, vm.cutoutVersion, vm.original) {
        if (vm.source == null) {
            vm.previewInfo = null
            return@LaunchedEffect
        }
        delay(PREVIEW_DELAY_MS)
        vm.previewInfo = withContext(Dispatchers.Default) {
            vm.render()?.let { PreviewInfo(it, it.encodeWebp(STICKER_MAX_BYTES)) }
        }
    }

    // The editor is always dark, so the system bar icons must be light on it.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (previous != null) controller.isAppearanceLightStatusBars = previous }
    }

    BackHandler(enabled = vm.tool != null) { vm.cancelTool() }
    BackHandler(enabled = vm.tool == null && vm.source != null) { confirmDiscard = true }

    if (confirmDiscard) ConfirmationDialog(
        title = stringResource(R.string.discard_title),
        question = stringResource(R.string.discard_question),
        onDismiss = { confirmed ->
            confirmDiscard = false
            if (confirmed) navigator.safeBack()
        }
    )

    pack?.let { actualPack ->
        val save = {
            scope.launch { save(vm, actualPack, context, snackbar, { saving = it }, navigator::navigateTo) }
            Unit
        }

        MaterialTheme(colorScheme = EditorColors, typography = MaterialTheme.typography) {
            Scaffold(
                containerColor = Color.Black,
                topBar = {
                    EditorTopBar(
                        vm = vm,
                        onBack = { if (vm.source == null) navigator.safeBack() else confirmDiscard = true },
                        onOpenEdits = { sheet = EditorSheet.EDITS },
                        onNewImage = pickImage
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbar) },
                bottomBar = {
                    if (vm.tool == null) EditorBottomBar(
                        vm = vm,
                        onOpenGrid = { sheet = EditorSheet.GRID },
                        onOpenSave = { sheet = EditorSheet.SAVE }
                    ) else Column {
                        ToolExtras(vm, snackbar)
                        ToolBar(vm)
                    }
                }
            ) { paddingValues ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(paddingValues)
                ) {
                    EditorCanvas(
                        vm = vm,
                        onPickImage = pickImage,
                        onOpenSave = { sheet = EditorSheet.SAVE },
                        onReapplyBackground = { reapplyBackground() }
                    )
                }
            }

            EditorSheets(
                vm = vm,
                sheet = sheet,
                packName = actualPack.pack.name,
                packStickerCount = actualPack.stickers.size,
                onDismiss = { sheet = null },
                onSave = {
                    sheet = null
                    save()
                }
            )
        }
    }
}

@Suppress("LongParameterList")
private suspend fun save(
    vm: StickerEditorViewModel,
    pack: StickerPackWithStickers,
    context: android.content.Context,
    snackbar: SnackbarHostState,
    setSaving: (Boolean) -> Unit,
    openSticker: (com.ramcosta.composedestinations.spec.Direction, androidx.navigation.NavOptionsBuilder.() -> Unit) -> Unit
) {
    when {
        vm.source == null -> snackbar.showSnackbar(context.getString(R.string.hint_choose_image))
        vm.source == Source.TEXT && vm.settings.text.text.isBlank() -> {
            vm.openTool(Tool.TEXT)
            snackbar.showSnackbar(context.getString(R.string.hint_enter_text))
        }

        !vm.hasEmoji -> snackbar.showSnackbar(context.getString(R.string.hint_pick_emoji))
        pack.stickers.size >= MAX_STICKERS_PER_PACK -> snackbar.showSnackbar(context.getString(R.string.error_pack_full))
        else -> {
            setSaving(true)
            val sticker = vm.save(context, pack.pack)
            setSaving(false)
            if (sticker == null) snackbar.showSnackbar(context.getString(R.string.error_save_failed))
            else openSticker(StickerScreenDestination(stickerId = sticker.id)) {
                popUpTo(StickerPackScreenDestination.route)
            }
        }
    }
}
