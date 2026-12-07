package com.aybrkaknc.sticky.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.aybrkaknc.sticky.ui.components.StickySnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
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
import androidx.compose.ui.unit.dp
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
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aybrkaknc.sticky.screens.sticker.EditDrafts
import com.aybrkaknc.sticky.util.IncomingImages
import java.io.File
import com.aybrkaknc.sticky.util.resolveStickerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_STICKERS_PER_PACK = 30
private const val PREVIEW_DELAY_MS = 120L
private const val MAX_PICKED = 10
private val CANVAS_TOP_GAP = 24.dp

/** The editor is a dark, image-first screen whatever the app theme is. */
internal val EditorColors = darkColorScheme(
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
fun CreateNewStickerScreen(packId: Long, sourceFile: String? = null, startText: Boolean = false) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val vm = viewModel<StickerEditorViewModel>()

    val pack by Database.pack(packId).collectAsState(initial = null)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }

    fun openImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        vm.queue.clear()
        vm.queue.addAll(uris)
        scope.launch { vm.loadNext(context) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICKED)) { uris ->
        openImages(uris)
    }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val photoFile = remember { File(context.cacheDir, "shared").apply { mkdirs() }.resolve("camera.jpg") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) openImages(listOf(Uri.fromFile(photoFile)))
    }
    val takePhoto = {
        camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile))
    }
    val reapplyBackground = {
        if (BackgroundModel.isReady(context)) scope.launch {
            if (!vm.removeBackground(context)) snackbar.showSnackbar(context.getString(R.string.error_background_failed))
        } else vm.openTool(Tool.BACKGROUND)
    }

    LaunchedEffect(sourceFile) {
        if (vm.source != null) return@LaunchedEffect
        val shared = IncomingImages.take()
        when {
            shared.isNotEmpty() -> openImages(shared)
            sourceFile != null -> withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(context.resolveStickerImage(sourceFile).path)
            }?.let { vm.loadSticker(it) }
            startText -> vm.startText()
            else -> EditDrafts.load(context, packId)?.let {
                vm.restoreDraft(it)
                snackbar.showSnackbar(context.getString(R.string.draft_restored))
            }
        }
    }

    // An unfinished sticker survives the app being closed; it is dropped once it is saved or discarded.
    val lifecycleOwner = LocalLifecycleOwner.current
    val keepDraft = remember { booleanArrayOf(true) }
    DisposableEffect(lifecycleOwner, packId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && sourceFile == null && keepDraft[0]) EditDrafts.save(context, packId, vm)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The picture is redrawn as fast as it can be while a drag goes on. The slow WebP size check only runs once the edits pause.
    LaunchedEffect(vm) {
        var encodeJob: Job? = null
        snapshotFlow { listOf(vm.source, vm.settings, vm.cutout, vm.cutoutVersion, vm.original) }
            .conflate()
            .collect {
                encodeJob?.cancel()
                val bitmap = if (vm.source == null) null else withContext(Dispatchers.Default) { vm.render() }
                val last = vm.previewInfo
                if (bitmap == null) {
                    vm.previewInfo = null
                } else if (last == null) {
                    vm.previewInfo = withContext(Dispatchers.Default) { PreviewInfo(bitmap, bitmap.encodeWebp(STICKER_MAX_BYTES)) }
                } else {
                    vm.previewInfo = PreviewInfo(bitmap, last.webp)
                    encodeJob = launch {
                        delay(PREVIEW_DELAY_MS)
                        val webp = withContext(Dispatchers.Default) { bitmap.encodeWebp(STICKER_MAX_BYTES) }
                        vm.previewInfo = PreviewInfo(bitmap, webp)
                    }
                }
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

    // While a picture is being edited the system back gesture only closes an open tool, so an edge swipe cannot
    // throw the whole sticker away. The arrow on screen is the only way out of the editor.
    BackHandler(enabled = vm.source != null) { if (vm.tool != null) vm.cancelTool() }

    if (confirmDiscard) ConfirmationDialog(
        icon = Icons.Filled.Warning,
        danger = true,
        title = stringResource(R.string.discard_title),
        question = stringResource(R.string.discard_question),
        onDismiss = { confirmed ->
            confirmDiscard = false
            if (confirmed) {
                keepDraft[0] = false
                EditDrafts.clear(context, packId)
                navigator.safeBack()
            }
        }
    )

    pack?.let { actualPack ->
        val save = { another: Boolean ->
            scope.launch {
                val saved = save(vm, actualPack, context, snackbar, another, { saving = it }, navigator::navigateTo)
                if (saved) {
                    keepDraft[0] = another
                    EditDrafts.clear(context, packId)
                }
            }
            Unit
        }

        MaterialTheme(colorScheme = EditorColors, typography = MaterialTheme.typography) {
            Scaffold(
                modifier = Modifier.systemGestureExclusion(),
                containerColor = Color.Black,
                topBar = {
                    EditorTopBar(
                        vm = vm,
                        onBack = { if (vm.source == null) navigator.safeBack() else confirmDiscard = true },
                        onOpenEdits = { sheet = EditorSheet.EDITS },
                        onNewImage = pickImage
                    )
                },
                snackbarHost = { StickySnackbarHost(hostState = snackbar) },
                bottomBar = {
                    if (vm.tool == null) EditorBottomBar(
                        vm = vm,
                        onOpenGrid = { sheet = EditorSheet.GRID },
                        onOpenSave = { sheet = EditorSheet.SAVE }
                    ) else Column {
                        ToolExtras(vm, snackbar)
                        ToolBar(vm, snackbar)
                    }
                }
            ) { paddingValues ->
                BoxWithConstraints(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize().padding(paddingValues).padding(top = CANVAS_TOP_GAP)
                ) {
                    // A tall panel under the canvas leaves less room than the screen is wide, so the square shrinks to fit.
                    val side = minOf(maxWidth, maxHeight)
                    EditorCanvas(
                        modifier = Modifier.size(side),
                        vm = vm,
                        onPickImage = pickImage,
                        onTakePhoto = takePhoto,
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
                    save(false)
                },
                onSaveAnother = {
                    sheet = null
                    save(true)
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
    another: Boolean,
    setSaving: (Boolean) -> Unit,
    openSticker: (com.ramcosta.composedestinations.spec.Direction, androidx.navigation.NavOptionsBuilder.() -> Unit) -> Unit
) : Boolean {
    val problem = when {
        vm.source == null -> R.string.hint_choose_image
        vm.source == Source.TEXT && vm.settings.text.text.isBlank() -> {
            vm.openTool(Tool.TEXT)
            R.string.hint_enter_text
        }
        !vm.hasEmoji -> R.string.hint_pick_emoji
        (vm.previewInfo?.webp?.bytes?.size ?: 0) > STICKER_MAX_BYTES -> R.string.error_too_large
        pack.stickers.size >= MAX_STICKERS_PER_PACK -> R.string.error_pack_full
        else -> null
    }
    if (problem != null) {
        snackbar.showSnackbar(context.getString(problem))
        return false
    }

    setSaving(true)
    val sticker = vm.save(context, pack.pack)
    setSaving(false)
    if (sticker == null) {
        snackbar.showSnackbar(context.getString(R.string.error_save_failed))
        return false
    }
    if (another) {
        vm.clear()
        val more = vm.queue.size
        vm.loadNext(context)
        snackbar.showSnackbar(
            if (more > 0) context.getString(R.string.sticker_added_more, more) else context.getString(R.string.sticker_added)
        )
    } else openSticker(StickerScreenDestination(stickerId = sticker.id)) {
        popUpTo(StickerPackScreenDestination.route)
    }
    return true
}
