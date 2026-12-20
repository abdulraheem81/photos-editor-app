package com.example.photoeditor3dlut

import android.graphics.Color as AndroidColor
import android.net.Uri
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compare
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
import com.example.photoeditor3dlut.ui.studio.AuroraBackground
import com.example.photoeditor3dlut.ui.studio.CompareViewer
import com.example.photoeditor3dlut.ui.studio.EmptyStageHint
import com.example.photoeditor3dlut.ui.studio.GlassChip
import com.example.photoeditor3dlut.ui.studio.GlassPanel
import com.example.photoeditor3dlut.ui.studio.GlowButton
import com.example.photoeditor3dlut.ui.studio.GlowProgressBar
import com.example.photoeditor3dlut.ui.studio.GradientTitle
import com.example.photoeditor3dlut.ui.studio.HistogramView
import com.example.photoeditor3dlut.ui.studio.HoldOrb
import com.example.photoeditor3dlut.ui.studio.ImageExplorer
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
                SegmentedTabs(
                    items = listOf(
                        TabItem("Studio", Icons.Rounded.Photo),
                        TabItem(if (state.bulkUris.isEmpty()) "Batch" else "Batch ${state.bulkUris.size}", Icons.Rounded.Collections)
                    ),
                    selectedIndex = mode,
                    onSelect = { mode = it },
                    modifier = Modifier.width(210.dp),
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
                        onReset = { viewModel.resetAdjustments() }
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
                    contentHeight = 196.dp,
                    onImportCube = { cubePicker.launch(arrayOf("*/*")) }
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
                            onClick = { viewModel.saveSinglePhoto() },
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
                            onClick = { viewModel.runBulkExport() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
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
    onReset: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        CompareViewer(
            before = original,
            after = preview,
            modifier = Modifier.fillMaxSize(),
            compare = compare,
            showOriginal = holdOriginal,
            busy = state.isRendering || state.isSavingSingle,
            resetKey = state.singleUri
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
                visible = showHistogram && !compare,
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
                IconOrb(Icons.Rounded.BarChart, "Histogram", onToggleHistogram, active = showHistogram, size = 40.dp)
                IconOrb(Icons.Rounded.Compare, "Split compare", onToggleCompare, active = compare, size = 40.dp)
                HoldOrb(Icons.Rounded.Visibility, "Hold to see original", onHold, size = 40.dp)
                IconOrb(Icons.Rounded.Refresh, "Reset adjustments", onReset, enabled = !state.adjustments.isDefault, size = 40.dp)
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
