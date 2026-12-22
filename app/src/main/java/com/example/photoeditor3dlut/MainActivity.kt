package com.example.photoeditor3dlut

import android.graphics.Color as AndroidColor
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.photoeditor3dlut.ui.EditorUiState
import com.example.photoeditor3dlut.ui.EditorViewModel
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import com.example.photoeditor3dlut.filter.ImageEngine
import com.example.photoeditor3dlut.ui.studio.AboutPanel
import com.example.photoeditor3dlut.ui.studio.CropBox
import com.example.photoeditor3dlut.ui.studio.ViewerState
import com.example.photoeditor3dlut.ui.studio.rememberViewerState
import com.example.photoeditor3dlut.ui.studio.AuroraBackground
import com.example.photoeditor3dlut.ui.studio.DeveloperInfo
import com.example.photoeditor3dlut.ui.studio.CompareViewer
import com.example.photoeditor3dlut.ui.studio.EmptyStageHint
import com.example.photoeditor3dlut.ui.studio.GlassChip
import com.example.photoeditor3dlut.ui.studio.GlassPanel
import com.example.photoeditor3dlut.ui.studio.GlowButton
import com.example.photoeditor3dlut.ui.studio.GlowProgressBar
import com.example.photoeditor3dlut.ui.studio.GradientTitle
import com.example.photoeditor3dlut.ui.studio.HistogramView
import com.example.photoeditor3dlut.ui.studio.HoldOrb
import androidx.compose.ui.platform.LocalContext
import com.example.photoeditor3dlut.ads.AdConfig
import com.example.photoeditor3dlut.ads.ProUnlockDialog
import com.example.photoeditor3dlut.ads.UnityBanner
import com.example.photoeditor3dlut.ads.findActivity
import com.example.photoeditor3dlut.data.PhotoRepository
import com.example.photoeditor3dlut.filter.LookCategories
import com.example.photoeditor3dlut.filter.Lut3D
import com.example.photoeditor3dlut.ui.studio.ExplorerImage
import com.example.photoeditor3dlut.ui.studio.ExportPanel
import com.example.photoeditor3dlut.ui.studio.ImageExplorer
import com.example.photoeditor3dlut.ui.studio.StudioTextField
import com.example.photoeditor3dlut.ui.studio.cleanFileNameInput
import com.example.photoeditor3dlut.ui.studio.sanitizeFileName
import com.example.photoeditor3dlut.ui.studio.SmallPill
import com.example.photoeditor3dlut.ui.studio.IconOrb
import com.example.photoeditor3dlut.ui.studio.SegmentedTabs
import com.example.photoeditor3dlut.ui.studio.StatusToast
import com.example.photoeditor3dlut.ui.studio.Studio
import com.example.photoeditor3dlut.ui.studio.StudioTheme
import com.example.photoeditor3dlut.ui.studio.TabItem
import com.example.photoeditor3dlut.ui.studio.ToolCategory
import com.example.photoeditor3dlut.ui.studio.ToolDock
import com.example.photoeditor3dlut.ui.studio.glass
import com.example.photoeditor3dlut.ui.studio.neonGlow
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme {
                PhotoEditorApp()
            }
        }
    }
}

@Composable
fun PhotoEditorApp(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable { mutableStateOf(ToolCategory.LOOKS) }
    var compare by remember { mutableStateOf(false) }
    var holdOriginal by remember { mutableStateOf(false) }
    var showHistogram by rememberSaveable { mutableStateOf(true) }
    // Built-in explorer: null = closed, 0 = open one photo, 1 = select many (batch)
    var explorerMode by rememberSaveable { mutableStateOf<Int?>(null) }
    var lastExplorerMode by rememberSaveable { mutableIntStateOf(0) }
    // Export screen: null = closed, 0 = single photo, 1 = batch
    var exportMode by rememberSaveable { mutableStateOf<Int?>(null) }
    var lastExportMode by rememberSaveable { mutableIntStateOf(0) }
    // Ads: Pro-look unlock prompt (rewarded) and interstitial after exports
    val activity = LocalContext.current.findActivity()
    var proPrompt by remember { mutableStateOf<Lut3D?>(null) }
    var showProDialog by remember { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    // Zoom & pan live here, so they stay the same while you switch looks, tools, modes or photos.
    val viewerState = rememberViewerState()
    LaunchedEffect(mode, category) { viewModel.setCropEditing(mode == 0 && category == ToolCategory.CROP) }
    val frameAspect = if (state.baseWidth > 0 && state.baseHeight > 0) {
        val (fw, fh) = ImageEngine.orientedSize(state.baseWidth, state.baseHeight, state.adjustments.rotation)
        fw.toFloat() / fh
    } else 1f
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"
    }
    LaunchedEffect(Unit) {
        viewModel.exportFinished.collect {
            delay(700) // let the "Exported" toast appear first
            activity?.let { viewModel.ads.maybeShowInterstitial(it) }
        }
    }
    val isLocked: (Lut3D) -> Boolean = { lut ->
        AdConfig.LOCK_PRO_LOOKS &&
            lut.category != LookCategories.SIGNATURE &&
            lut.category != LookCategories.CUSTOM &&
            !viewModel.ads.isProUnlocked
    }

    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            compare = false
            viewModel.selectSinglePhoto(uri)
        }
    }
    val bulkPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)) { uris ->
        if (uris.isNotEmpty()) viewModel.selectBulkPhotos(uris)
    }
    val cubePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importCubeLut(uri)
    }
    val systemPickSingle = { singlePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val systemPickBulk = { bulkPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshLibrary()
    }
    val requestLibraryAccess = { permissionLauncher.launch(viewModel.library.requiredPermissions) }
    val openExplorer = { multi: Boolean ->
        val m = if (multi) 1 else 0
        explorerMode = m
        lastExplorerMode = m
        viewModel.refreshLibrary()
        if (!viewModel.library.hasAccess()) requestLibraryAccess()
    }
    val pickSingle = { openExplorer(false) }
    val pickBulk = { openExplorer(true) }
    val loadThumb: suspend (com.example.photoeditor3dlut.ui.studio.ExplorerImage, Int) -> ImageBitmap? =
        { img, px -> viewModel.libraryThumbnail(img, px) }
    BackHandler(enabled = explorerMode != null) { explorerMode = null }
    BackHandler(enabled = exportMode != null) { exportMode = null }
    BackHandler(enabled = showProDialog) { showProDialog = false }
    BackHandler(enabled = showAbout) { showAbout = false }
    val openExport = { multi: Boolean ->
        val m = if (multi) 1 else 0
        exportMode = m
        lastExportMode = m
        if (!multi && state.exportOptions.name.isBlank()) {
            viewModel.setExportOptions(state.exportOptions.copy(name = viewModel.defaultExportName()))
        }
        if (viewModel.library.hasAccess() && state.libraryImages.isEmpty()) viewModel.refreshLibrary()
    }

    val previewImage = remember(state.singlePreview) { state.singlePreview?.asImageBitmap() }
    val originalImage = remember(state.singleOriginal) { state.singleOriginal?.asImageBitmap() }
    val thumbImages = remember(state.presetThumbs) { state.presetThumbs.mapValues { it.value.asImageBitmap() } }
    val bulkImages = remember(state.bulkPreviews) { state.bulkPreviews.map { it.asImageBitmap() } }

    val toast = if (mode == 0) state.singleMessage else state.bulkMessage
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(3200)
            viewModel.clearMessages()
        }
    }

    AuroraBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // ---------------------------------------------------------------- Header
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    GradientTitle("LUT Studio")
                    Text("3D LUT · Light · Film", color = Studio.TextSecondary, fontSize = 11.sp, letterSpacing = 0.6.sp)
                }
                IconOrb(Icons.Rounded.Info, "About", { showAbout = true }, size = 40.dp)
                Spacer(Modifier.width(8.dp))
                SegmentedTabs(
                    items = listOf(
                        TabItem("Studio", Icons.Rounded.Photo),
                        TabItem(if (state.bulkUris.isEmpty()) "Batch" else "Batch ${state.bulkUris.size}", Icons.Rounded.Collections)
                    ),
                    selectedIndex = mode,
                    onSelect = { mode = it },
                    modifier = Modifier.width(196.dp),
                    height = 42.dp
                )
            }

            // ---------------------------------------------------------------- Stage
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (mode == 0) {
                    SingleStage(
                        state = state,
                        preview = previewImage,
                        original = originalImage,
                        compare = compare,
                        holdOriginal = holdOriginal,
                        showHistogram = showHistogram,
                        onPick = pickSingle,
                        onToggleCompare = { compare = !compare },
                        onHold = { holdOriginal = it },
                        onToggleHistogram = { showHistogram = !showHistogram },
                        onReset = { viewModel.resetAdjustments() },
                        viewerState = viewerState,
                        onCropChange = { b ->
                            viewModel.updateAdjustments {
                                it.copy(cropLeft = b.left, cropTop = b.top, cropRight = b.right, cropBottom = b.bottom)
                            }
                        },
                        canUndo = viewModel.history.canUndo,
                        canRedo = viewModel.history.canRedo,
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() }
                    )
                } else {
                    BatchStage(state = state, images = bulkImages, onPick = pickBulk)
                }
            }

            Spacer(Modifier.height(14.dp))

            // ---------------------------------------------------------------- Dock
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                glow = Studio.Violet.copy(alpha = 0.5f),
                contentPadding = PaddingValues(14.dp)
            ) {
                ToolDock(
                    category = category,
                    onCategoryChange = { category = it },
                    presets = state.presets,
                    selectedPresetId = state.selectedPreset.id,
                    presetThumbs = thumbImages,
                    onSelectPreset = { viewModel.selectPreset(it) },
                    adjustments = state.adjustments,
                    onUpdate = { viewModel.updateAdjustments(it) },
                    contentHeight = 214.dp,
                    onImportCube = { cubePicker.launch(arrayOf("*/*")) },
                    isLocked = isLocked,
                    frameAspect = frameAspect,
                    onLockedSelect = {
                        proPrompt = it
                        showProDialog = true
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (mode == 0) {
                        GlowButton(
                            text = if (state.singleUri == null) "Open photo" else "Replace",
                            icon = Icons.Rounded.AddPhotoAlternate,
                            primary = false,
                            onClick = pickSingle,
                            modifier = Modifier.weight(1f)
                        )
                        GlowButton(
                            text = if (state.isSavingSingle) "Exporting…" else "Export",
                            icon = Icons.Rounded.IosShare,
                            enabled = state.singleUri != null,
                            loading = state.isSavingSingle,
                            onClick = { openExport(false) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        GlowButton(
                            text = "Select photos",
                            icon = Icons.Rounded.Collections,
                            primary = false,
                            enabled = !state.isProcessingBulk,
                            onClick = pickBulk,
                            modifier = Modifier.weight(1f)
                        )
                        GlowButton(
                            text = if (state.isProcessingBulk) "${state.bulkCompleted}/${state.bulkTotal}" else "Export all",
                            icon = Icons.Rounded.IosShare,
                            enabled = state.bulkUris.isNotEmpty(),
                            loading = state.isProcessingBulk,
                            onClick = { openExport(true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            UnityBanner(Modifier.padding(bottom = 4.dp))
        }

        // -------------------------------------------------------------------- Explorer overlay
        AnimatedVisibility(
            visible = explorerMode != null,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            val multi = (explorerMode ?: lastExplorerMode) == 1
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xF206060B), Color(0xFA030306))))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            ) {
                ImageExplorer(
                    images = state.libraryImages,
                    loading = state.libraryLoading,
                    multiSelect = multi,
                    loadThumbnail = loadThumb,
                    onOpen = { picked ->
                        explorerMode = null
                        if (multi) {
                            mode = 1
                            viewModel.selectBulkPhotos(picked.map { Uri.parse(it.key) })
                        } else {
                            picked.firstOrNull()?.let {
                                mode = 0
                                compare = false
                                viewModel.selectSinglePhoto(Uri.parse(it.key))
                            }
                        }
                    },
                    onClose = { explorerMode = null },
                    actions = {
                        if (state.libraryPartial) {
                            SmallPill("Manage access", requestLibraryAccess)
                            Spacer(Modifier.width(8.dp))
                        }
                        SmallPill("System picker", {
                            explorerMode = null
                            if (multi) systemPickBulk() else systemPickSingle()
                        })
                    },
                    emptyContent = if (!state.libraryAccess) {
                        {
                            Icon(Icons.Rounded.PhotoLibrary, null, tint = Studio.Violet, modifier = Modifier.size(54.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("Allow photo access", color = Studio.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "LUT Studio needs access to browse your albums",
                                color = Studio.TextSecondary,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(18.dp))
                            GlowButton(text = "Allow access", icon = Icons.Rounded.PhotoLibrary, onClick = requestLibraryAccess)
                            Spacer(Modifier.height(12.dp))
                            SmallPill("Use system picker instead", {
                                explorerMode = null
                                if (multi) systemPickBulk() else systemPickSingle()
                            })
                        }
                    } else null
                )
            }
        }

        // -------------------------------------------------------------------- Export overlay
        AnimatedVisibility(
            visible = exportMode != null,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 }
        ) {
            val multi = (exportMode ?: lastExportMode) == 1
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xF206060B), Color(0xFA030306))))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            ) {
                ExportPanel(
                    title = if (multi) "Export batch" else "Export photo",
                    subtitle = if (multi) "${state.bulkUris.size} photos · ${state.selectedPreset.name}"
                    else "Look: ${state.selectedPreset.name}",
                    options = state.exportOptions,
                    onOptionsChange = { viewModel.setExportOptions(it) },
                    nameLabel = if (multi) "Name prefix" else "File name",
                    namePlaceholder = if (multi) "Optional, e.g. trip_" else "LUTStudio_photo",
                    destinationLabel = "Album",
                    preview = if (multi) bulkImages.firstOrNull() else previewImage,
                    exporting = if (multi) state.isProcessingBulk else state.isSavingSingle,
                    exportEnabled = if (multi) state.bulkUris.isNotEmpty() && !state.isProcessingBulk else state.singleUri != null,
                    exportText = if (multi) "Export ${state.bulkUris.size} photos" else "Export photo",
                    onExport = {
                        if (multi) {
                            exportMode = null
                            viewModel.runBulkExport()
                        } else {
                            viewModel.saveSinglePhoto { ok -> if (ok) exportMode = null }
                        }
                    },
                    onClose = { exportMode = null }
                ) {
                    AlbumPicker(
                        selected = state.exportAlbum,
                        libraryImages = state.libraryImages,
                        onSelect = { viewModel.setExportAlbum(it) }
                    )
                }
            }
        }

        // -------------------------------------------------------------------- Pro looks (rewarded)
        ProUnlockDialog(
            visible = showProDialog,
            lookName = proPrompt?.name,
            adReady = viewModel.ads.rewardedReady,
            onWatch = {
                showProDialog = false
                val act = activity
                if (act != null) {
                    viewModel.ads.showRewarded(act) { unlocked, watched ->
                        if (unlocked) {
                            proPrompt?.let { viewModel.selectPreset(it) }
                            viewModel.showMessage(
                                if (watched) "Thanks! Pro looks unlocked for 24 hours" else "Pro looks unlocked for 24 hours"
                            )
                        } else {
                            viewModel.showMessage("Watch the full video to unlock Pro looks")
                        }
                    }
                }
            },
            onDismiss = { showProDialog = false }
        )

        // -------------------------------------------------------------------- About
        AboutPanel(
            visible = showAbout,
            version = versionName,
            onEmail = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${DeveloperInfo.EMAIL}"))
                            .putExtra(Intent.EXTRA_SUBJECT, "LUT Studio")
                    )
                }.onFailure { viewModel.showMessage("No email app found") }
            },
            onPhone = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${DeveloperInfo.phoneDigits}")))
                }.onFailure { viewModel.showMessage("No phone app found") }
            },
            onCopied = { viewModel.showMessage(it) },
            onDismiss = { showAbout = false }
        )

        StatusToast(
            message = toast,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp, start = 24.dp, end = 24.dp)
        )
    }
}

@Composable
private fun SingleStage(
    state: EditorUiState,
    preview: ImageBitmap?,
    original: ImageBitmap?,
    compare: Boolean,
    holdOriginal: Boolean,
    showHistogram: Boolean,
    onPick: () -> Unit,
    onToggleCompare: () -> Unit,
    onHold: (Boolean) -> Unit,
    onToggleHistogram: () -> Unit,
    onReset: () -> Unit,
    viewerState: ViewerState,
    onCropChange: (CropBox) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    val cropMode = state.cropEditing
    val a = state.adjustments
    Box(Modifier.fillMaxSize()) {
        CompareViewer(
            before = original,
            after = preview,
            modifier = Modifier.fillMaxSize(),
            compare = compare && !cropMode,
            showOriginal = holdOriginal && !cropMode,
            busy = state.isRendering || state.isSavingSingle,
            state = viewerState,
            cropMode = cropMode,
            crop = CropBox(a.cropLeft, a.cropTop, a.cropRight, a.cropBottom),
            cropAspect = a.cropAspect,
            onCropChange = onCropChange
        ) {
            EmptyStageHint(
                title = "Open a photo",
                subtitle = "Tap to start grading with light & 3D LUTs",
                icon = Icons.Rounded.AddPhotoAlternate,
                onClick = onPick
            )
        }

        if (preview != null) {
            AnimatedVisibility(
                visible = showHistogram && !compare && !cropMode,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                HistogramView(
                    histogram = state.histogram,
                    modifier = Modifier
                        .width(118.dp)
                        .height(58.dp)
                        .glass(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(6.dp)
                )
            }
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!cropMode) {
                    IconOrb(Icons.Rounded.BarChart, "Histogram", onToggleHistogram, active = showHistogram, size = 40.dp)
                    IconOrb(Icons.Rounded.Compare, "Split compare", onToggleCompare, active = compare, size = 40.dp)
                    HoldOrb(Icons.Rounded.Visibility, "Hold to see original", onHold, size = 40.dp)
                }
                IconOrb(Icons.Rounded.Refresh, "Reset adjustments", onReset, enabled = !state.adjustments.isDefault, size = 40.dp)
            }
            if (!compare || cropMode) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconOrb(Icons.AutoMirrored.Rounded.Undo, "Undo", onUndo, enabled = canUndo, size = 38.dp)
                    IconOrb(Icons.AutoMirrored.Rounded.Redo, "Redo", onRedo, enabled = canRedo, size = 38.dp)
                }
            }
        }
    }
}

@Composable
private fun BatchStage(
    state: EditorUiState,
    images: List<ImageBitmap>,
    onPick: () -> Unit
) {
    GlassPanel(
        modifier = Modifier.fillMaxSize(),
        corner = 28.dp,
        glow = Studio.Violet.copy(alpha = 0.4f),
        contentPadding = PaddingValues(14.dp)
    ) {
        if (state.bulkUris.isEmpty()) {
            EmptyStageHint(
                title = "Batch grading",
                subtitle = "Select up to 50 photos and apply one look",
                icon = Icons.Rounded.Collections,
                onClick = onPick
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${state.bulkUris.size} photos", color = Studio.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("Look: ${state.selectedPreset.name}", color = Studio.TextSecondary, fontSize = 12.sp)
                }
                if (state.bulkUris.size > images.size) {
                    GlassChip("+${state.bulkUris.size - images.size} MORE")
                }
            }
            Spacer(Modifier.height(12.dp))
            if (state.isProcessingBulk && state.bulkTotal > 0) {
                GlowProgressBar(state.bulkCompleted.toFloat() / state.bulkTotal)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Rendering ${state.bulkCompleted} of ${state.bulkTotal} in full resolution",
                    color = Studio.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(images) { index, img ->
                    val done = state.bulkResults.getOrNull(index)?.savedUri != null ||
                        (state.isProcessingBulk && index < state.bulkCompleted)
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .neonGlow(if (done) Studio.Cyan else Studio.Violet, 8.dp, 16.dp, 0.6f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                    ) {
                        Image(img, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        if (done) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(10.dp)
                                    .neonGlow(Studio.Cyan, 6.dp, 5.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Studio.Cyan)
                            )
                        }
                    }
                }
            }
        }
    }
}


/** Album destination for exports (MediaStore relative path). */
@Composable
private fun AlbumPicker(
    selected: String,
    libraryImages: List<ExplorerImage>,
    onSelect: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        Text("Photos are saved to your Pictures folder", color = Studio.TextSecondary, fontSize = 13.sp)
        return
    }
    val albums = remember(libraryImages, selected) {
        val map = LinkedHashMap<String, String>()
        map[PhotoRepository.DEFAULT_ALBUM] = "LUT Studio"
        map["${PhotoRepository.DEFAULT_ALBUM}/Batch"] = "LUT Studio · Batch"
        val sel = selected.trim('/')
        if (sel !in map) map[sel] = sel.substringAfterLast('/')
        libraryImages.asSequence()
            .map { it.folderPath.trim('/') to it.folderName }
            .filter { (path, _) -> path.startsWith("Pictures") || path.startsWith("DCIM") }
            .distinctBy { it.first }
            .take(40)
            .forEach { (path, name) -> if (path !in map) map[path] = name }
        map.toList()
    }
    var newAlbum by remember { mutableStateOf("") }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(albums, key = { it.first }) { (path, label) ->
            SelectPill(label, path == selected.trim('/')) { onSelect(path) }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        StudioTextField(
            value = newAlbum,
            onValueChange = { newAlbum = cleanFileNameInput(it) },
            placeholder = "New album name",
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        SmallPill("Create", {
            if (newAlbum.isNotBlank()) {
                onSelect("Pictures/" + sanitizeFileName(newAlbum, "LUT Studio"))
                newAlbum = ""
            }
        })
    }
    Spacer(Modifier.height(8.dp))
    Text("Saves to ${selected.trim('/')}/", color = Studio.TextMuted, fontSize = 12.sp)
}

@Composable
private fun SelectPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text,
        color = if (selected) Color.White else Studio.TextSecondary,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .neonGlow(Studio.Violet, 10.dp, 14.dp, if (selected) 0.8f else 0f)
            .clip(shape)
            .background(if (selected) Studio.AccentBrush else Studio.GlassFill)
            .border(1.dp, Studio.GlassStroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}
