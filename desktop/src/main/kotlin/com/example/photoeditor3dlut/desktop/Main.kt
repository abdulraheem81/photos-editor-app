package com.example.photoeditor3dlut.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import com.example.photoeditor3dlut.desktop.studio.ExplorerImage
import com.example.photoeditor3dlut.desktop.studio.ExportFormat
import com.example.photoeditor3dlut.desktop.studio.ExportOptions
import com.example.photoeditor3dlut.desktop.studio.ExportPanel
import com.example.photoeditor3dlut.desktop.studio.FolderBrowser
import com.example.photoeditor3dlut.desktop.studio.ImageExplorer
import com.example.photoeditor3dlut.desktop.studio.cleanFileNameInput
import com.example.photoeditor3dlut.desktop.studio.sanitizeFileName
import javax.imageio.IIOImage
import javax.imageio.ImageWriteParam
import kotlin.math.max
import com.example.photoeditor3dlut.desktop.studio.SmallPill
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.foundation.focusable
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import com.example.photoeditor3dlut.desktop.studio.AboutPanel
import com.example.photoeditor3dlut.desktop.studio.CropBox
import com.example.photoeditor3dlut.desktop.studio.EditHistory
import com.example.photoeditor3dlut.desktop.studio.rememberViewerState
import com.example.photoeditor3dlut.desktop.studio.AuroraBackground
import com.example.photoeditor3dlut.desktop.studio.DeveloperInfo
import com.example.photoeditor3dlut.desktop.studio.CompareViewer
import com.example.photoeditor3dlut.desktop.studio.EmptyStageHint
import com.example.photoeditor3dlut.desktop.studio.GlassChip
import com.example.photoeditor3dlut.desktop.studio.GlassPanel
import com.example.photoeditor3dlut.desktop.studio.GlowButton
import com.example.photoeditor3dlut.desktop.studio.GlowProgressBar
import com.example.photoeditor3dlut.desktop.studio.GradientTitle
import com.example.photoeditor3dlut.desktop.studio.HistogramView
import com.example.photoeditor3dlut.desktop.studio.HoldOrb
import com.example.photoeditor3dlut.desktop.studio.IconOrb
import com.example.photoeditor3dlut.desktop.studio.SectionLabel
import com.example.photoeditor3dlut.desktop.studio.SegmentedTabs
import com.example.photoeditor3dlut.desktop.studio.StatusToast
import com.example.photoeditor3dlut.desktop.studio.Studio
import com.example.photoeditor3dlut.desktop.studio.StudioTheme
import com.example.photoeditor3dlut.desktop.studio.TabItem
import com.example.photoeditor3dlut.desktop.studio.ToolCategory
import com.example.photoeditor3dlut.desktop.studio.ToolDock
import com.example.photoeditor3dlut.desktop.studio.neonGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "LUT Studio — 3D LUT Photo Editor",
        icon = painterResource("icon.png"),
        state = rememberWindowState(size = DpSize(1440.dp, 920.dp))
    ) {
        StudioTheme {
            DesktopPhotoEditorApp()
        }
    }
}

private class Jobs {
    var preview: Job? = null
    var thumbs: Job? = null
    var bulkPreview: Job? = null
    var library: Job? = null
}

@Composable
fun DesktopPhotoEditorApp() {
    val scope = rememberCoroutineScope()
    val jobs = remember { Jobs() }

    var mode by remember { mutableIntStateOf(0) }
    var category by remember { mutableStateOf(ToolCategory.LOOKS) }
    var presets by remember { mutableStateOf(Lut3DPresets.allPresets) }
    var selectedPreset by remember { mutableStateOf(presets.first()) }
    var adjustments by remember { mutableStateOf(AdjustmentParams()) }

    var singleFile by remember { mutableStateOf<File?>(null) }
    var singleBase by remember { mutableStateOf<BufferedImage?>(null) }
    var originalImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var histogram by remember { mutableStateOf<Histogram?>(null) }
    var rendering by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var thumbSource by remember { mutableStateOf<BufferedImage?>(null) }
    var presetThumbs by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var compare by remember { mutableStateOf(false) }
    var holdOriginal by remember { mutableStateOf(false) }
    var showHistogram by remember { mutableStateOf(true) }
    var showAbout by remember { mutableStateOf(false) }
    // Zoom & pan are hoisted: they stay the same while you switch looks, tools, modes or photos.
    val viewerState = rememberViewerState()
    val history = remember { EditHistory<Pair<Lut3D, AdjustmentParams>>() }
    val cropMode = mode == 0 && category == ToolCategory.CROP
    val rootFocus = remember { FocusRequester() }

    var bulkFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var bulkBase by remember { mutableStateOf<List<BufferedImage>>(emptyList()) }
    var bulkImages by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var isProcessingBulk by remember { mutableStateOf(false) }
    var bulkCompleted by remember { mutableIntStateOf(0) }

    val library = remember { DesktopLibrary() }
    var explorerMode by remember { mutableStateOf<Int?>(null) }
    var lastExplorerMode by remember { mutableIntStateOf(0) }
    var libraryRoots by remember { mutableStateOf(library.defaultRoots()) }
    var libraryImages by remember { mutableStateOf<List<ExplorerImage>>(emptyList()) }
    var libraryLoading by remember { mutableStateOf(false) }

    // Export screen: null = closed, 0 = single photo, 1 = batch
    var exportMode by remember { mutableStateOf<Int?>(null) }
    var lastExportMode by remember { mutableIntStateOf(0) }
    var exportOptions by remember { mutableStateOf(ExportOptions()) }
    var exportDir by remember {
        mutableStateOf(File(System.getProperty("user.home"), "Pictures").takeIf { it.isDirectory } ?: File(System.getProperty("user.home")))
    }

    fun refreshPreview() {
        val base = singleBase ?: return
        val preset = selectedPreset
        val adj = adjustments
        jobs.preview?.cancel()
        rendering = true
        // The Crop tool shows the whole frame with the crop box on top.
        val includeCrop = !(mode == 0 && category == ToolCategory.CROP)
        jobs.preview = scope.launch(Dispatchers.Default) {
            val edited = DesktopLut3DProcessor.apply(base, preset, adj, includeCrop) { isActive }
            val hist = DesktopLut3DProcessor.histogram(edited)
            val bitmap = edited.toComposeImageBitmap()
            // "Before" gets the same crop/rotation so the compare view lines up.
            val original = DesktopLut3DProcessor.geometry(base, adj, includeCrop).toComposeImageBitmap()
            ensureActive()
            withContext(Dispatchers.Main) {
                previewImage = bitmap
                originalImage = original
                histogram = hist
                rendering = false
            }
        }
    }

    fun refreshBulkPreviews() {
        val sources = bulkBase
        if (sources.isEmpty()) return
        val preset = selectedPreset
        val adj = adjustments
        jobs.bulkPreview?.cancel()
        jobs.bulkPreview = scope.launch(Dispatchers.Default) {
            delay(60)
            val edited = sources.map { DesktopLut3DProcessor.apply(it, preset, adj) { isActive }.toComposeImageBitmap() }
            ensureActive()
            withContext(Dispatchers.Main) { bulkImages = edited }
        }
    }

    fun refreshThumbnails() {
        val all = presets
        jobs.thumbs?.cancel()
        jobs.thumbs = scope.launch(Dispatchers.Default) {
            val src = thumbSource ?: run {
                val w = 168
                val h = 120
                DesktopLut3DProcessor.toImage(ImageEngine.sampleScene(w, h), w, h)
            }
            val px = DesktopLut3DProcessor.pixelsOf(src)
            val map = LinkedHashMap<String, ImageBitmap>()
            for (preset in all) {
                ensureActive()
                val out = ImageEngine.process(px, src.width, src.height, preset, AdjustmentParams()) { isActive }
                map[preset.id] = DesktopLut3DProcessor.toImage(out, src.width, src.height).toComposeImageBitmap()
            }
            withContext(Dispatchers.Main) { presetThumbs = map }
        }
    }

    fun refreshAll() {
        refreshPreview()
        refreshBulkPreviews()
    }

    LaunchedEffect(Unit) { refreshThumbnails() }
    LaunchedEffect(cropMode) { refreshPreview() }
    LaunchedEffect(Unit) { runCatching { rootFocus.requestFocus() } }

    fun editAdjustments(transform: (AdjustmentParams) -> AdjustmentParams) {
        val old = adjustments
        val new = transform(old)
        if (new == old) return
        history.record(selectedPreset to old)
        adjustments = new
        val onlyCropMoved = old.copy(
            cropLeft = new.cropLeft, cropTop = new.cropTop, cropRight = new.cropRight,
            cropBottom = new.cropBottom, cropAspect = new.cropAspect
        ) == new
        if (cropMode && onlyCropMoved) refreshBulkPreviews() else refreshAll()
    }

    fun choosePreset(preset: Lut3D) {
        if (preset.id == selectedPreset.id) return
        history.record(selectedPreset to adjustments, merge = false)
        selectedPreset = preset
        refreshAll()
    }

    fun undo() {
        val (p, a) = history.undo(selectedPreset to adjustments) ?: return
        selectedPreset = p
        adjustments = a
        refreshAll()
    }

    fun redo() {
        val (p, a) = history.redo(selectedPreset to adjustments) ?: return
        selectedPreset = p
        adjustments = a
        refreshAll()
    }
    val loadThumb: suspend (ExplorerImage, Int) -> ImageBitmap? = { img, px -> library.thumbnail(img, px) }
    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(3600)
            statusMessage = null
        }
    }

    val imageFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "bmp", "gif")

    fun browseSingle(): File? {
        val chooser = JFileChooser().apply { fileFilter = imageFilter }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
        return chooser.selectedFile
    }

    fun openSingle(file: File) {
        singleFile = file
        compare = false
        rendering = true
        scope.launch(Dispatchers.IO) {
            val loaded = runCatching { ImageIO.read(file) }.getOrNull()
            if (loaded == null) {
                withContext(Dispatchers.Main) {
                    rendering = false
                    statusMessage = "Could not read ${file.name}"
                }
                return@launch
            }
            val scaled = DesktopLut3DProcessor.scaleForPreview(loaded)
            val thumb = DesktopLut3DProcessor.scaleForPreview(scaled, maxDimension = 200)
            val original = scaled.toComposeImageBitmap()
            withContext(Dispatchers.Main) {
                singleBase = scaled
                originalImage = original
                thumbSource = thumb
                refreshPreview()
                refreshThumbnails()
            }
        }
    }

    fun saveSingle() {
        val file = singleFile ?: return
        exportDir = file.parentFile ?: exportDir
        exportOptions = exportOptions.copy(name = "edited_${file.nameWithoutExtension}")
        exportMode = 0
        lastExportMode = 0
    }

    fun doExportSingle() {
        val file = singleFile ?: return
        val options = exportOptions
        val dir = exportDir
        val preset = selectedPreset
        val adj = adjustments
        saving = true
        scope.launch(Dispatchers.Default) {
            var outName = ""
            val result = runCatching {
                val full = ImageIO.read(file) ?: error("Cannot read source image")
                val edited = resizeForExport(DesktopLut3DProcessor.apply(full, preset, adj), options)
                val out = reserveUniqueFile(dir, sanitizeFileName(options.name, "edited_${file.nameWithoutExtension}"), options.format.extension)
                outName = out.name
                writeImage(edited, out, options)
            }
            withContext(Dispatchers.Main) {
                saving = false
                if (result.isSuccess) exportMode = null
                statusMessage = if (result.isSuccess) "Exported $outName → ${dir.name}"
                else "Export failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }

    fun browseBulk(): List<File> {
        val chooser = JFileChooser().apply {
            isMultiSelectionEnabled = true
            fileFilter = imageFilter
        }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return emptyList()
        return chooser.selectedFiles.toList()
    }

    fun openBulk(files: List<File>) {
        if (files.isEmpty()) return
        bulkFiles = files
        bulkCompleted = 0
        statusMessage = "${files.size} photos queued for batch grading"
        scope.launch(Dispatchers.IO) {
            val thumbs = files.take(16).mapNotNull { f ->
                runCatching { ImageIO.read(f)?.let { DesktopLut3DProcessor.scaleForPreview(it, maxDimension = 360) } }.getOrNull()
            }
            withContext(Dispatchers.Main) {
                bulkBase = thumbs
                bulkImages = thumbs.map { it.toComposeImageBitmap() }
                refreshBulkPreviews()
            }
        }
    }

    // ---------------------------------------------------------------- Built-in explorer
    fun scanLibrary(roots: List<File> = libraryRoots) {
        jobs.library?.cancel()
        libraryLoading = true
        jobs.library = scope.launch {
            val found = runCatching { library.scan(roots) }.getOrDefault(emptyList())
            libraryImages = found
            libraryLoading = false
        }
    }

    fun openExplorer(multi: Boolean) {
        explorerMode = if (multi) 1 else 0
        lastExplorerMode = explorerMode ?: 0
        if (libraryImages.isEmpty() && !libraryLoading) scanLibrary()
    }

    fun pickSingle() = openExplorer(false)
    fun pickBulk() = openExplorer(true)

    fun addLibraryFolder() {
        val chooser = JFileChooser().apply {
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            dialogTitle = "Add a folder to the explorer"
        }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return
        val dir = chooser.selectedFile
        if (libraryRoots.none { it.absolutePath == dir.absolutePath }) libraryRoots = libraryRoots + dir
        scanLibrary()
        statusMessage = "Added ${dir.name} to the explorer"
    }

    fun exportBulk() {
        val first = bulkFiles.firstOrNull() ?: return
        exportDir = first.parentFile ?: exportDir
        exportOptions = exportOptions.copy(name = "edited_")
        exportMode = 1
        lastExportMode = 1
    }

    fun doExportBulk() {
        val outDir = exportDir
        val files = bulkFiles
        val preset = selectedPreset
        val adj = adjustments
        val options = exportOptions
        val prefix = cleanFileNameInput(options.name)
        exportMode = null
        isProcessingBulk = true
        bulkCompleted = 0
        scope.launch(Dispatchers.Default) {
            val semaphore = Semaphore(3)
            val failures = AtomicInteger(0)
            files.map { file ->
                async {
                    semaphore.withPermit {
                        runCatching {
                            val img = ImageIO.read(file) ?: error("unreadable")
                            val edited = resizeForExport(DesktopLut3DProcessor.apply(img, preset, adj), options)
                            val out = reserveUniqueFile(
                                outDir,
                                sanitizeFileName(prefix + file.nameWithoutExtension, file.nameWithoutExtension),
                                options.format.extension
                            )
                            writeImage(edited, out, options)
                        }.onFailure { failures.incrementAndGet() }
                        withContext(Dispatchers.Main) { bulkCompleted += 1 }
                    }
                }
            }.awaitAll()
            withContext(Dispatchers.Main) {
                isProcessingBulk = false
                val failed = failures.get()
                statusMessage = "Batch complete: ${files.size - failed} saved to ${outDir.name}" +
                    (if (failed > 0) " ($failed failed)" else "")
            }
        }
    }

    fun importCube() {
        val chooser = JFileChooser().apply { fileFilter = FileNameExtensionFilter("3D LUT (.cube)", "cube") }
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return
        val file = chooser.selectedFile
        runCatching {
            file.inputStream().use { Lut3DPresets.parseCube("custom_${System.currentTimeMillis()}", file.nameWithoutExtension, it) }
        }.onSuccess { lut ->
            presets = presets + lut
            selectedPreset = lut
            category = ToolCategory.LOOKS
            refreshAll()
            refreshThumbnails()
            statusMessage = "Loaded 3D LUT ${lut.name} (${lut.size}³)"
        }.onFailure { err ->
            statusMessage = "Failed to load .cube: ${err.message}"
        }
    }

    AuroraBackground(
        Modifier
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { e ->
                val mod = e.isCtrlPressed || e.isMetaPressed
                when {
                    e.type != KeyEventType.KeyDown || !mod -> false
                    e.key == Key.Z && e.isShiftPressed -> { redo(); true }
                    e.key == Key.Z -> { undo(); true }
                    e.key == Key.Y -> { redo(); true }
                    else -> false
                }
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(22.dp)
        ) {
            // ------------------------------------------------------------ Header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .neonGlow(Studio.Violet, 16.dp, 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Studio.AccentBrush)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("L", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    GradientTitle("LUT Studio", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text("3D LUT grading · cinematic light · film & lens effects", color = Studio.TextSecondary, fontSize = 12.sp)
                }
                SegmentedTabs(
                    items = listOf(
                        TabItem("Studio", Icons.Rounded.Photo),
                        TabItem(if (bulkFiles.isEmpty()) "Batch" else "Batch · ${bulkFiles.size}", Icons.Rounded.Collections)
                    ),
                    selectedIndex = mode,
                    onSelect = { mode = it },
                    modifier = Modifier.width(300.dp),
                    height = 46.dp
                )
                Spacer(Modifier.width(16.dp))
                IconOrb(Icons.AutoMirrored.Rounded.Undo, "Undo (Ctrl/⌘+Z)", { undo() }, enabled = history.canUndo)
                Spacer(Modifier.width(10.dp))
                IconOrb(Icons.AutoMirrored.Rounded.Redo, "Redo (Ctrl/⌘+Shift+Z)", { redo() }, enabled = history.canRedo)
                Spacer(Modifier.width(10.dp))
                IconOrb(Icons.Rounded.Info, "About", { showAbout = true })
                Spacer(Modifier.width(10.dp))
                IconOrb(Icons.Rounded.FileOpen, "Import .cube LUT", { importCube() })
                Spacer(Modifier.width(10.dp))
                IconOrb(
                    Icons.Rounded.Refresh,
                    "Reset adjustments",
                    {
                        history.record(selectedPreset to adjustments, merge = false)
                        adjustments = AdjustmentParams()
                        selectedPreset = presets.first()
                        refreshAll()
                        statusMessage = "Reset to original"
                    }
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(Modifier.weight(1f).fillMaxWidth()) {
                // -------------------------------------------------------- Stage
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (mode == 0) {
                        CompareViewer(
                            before = originalImage,
                            after = previewImage,
                            modifier = Modifier.fillMaxSize(),
                            compare = compare && !cropMode,
                            showOriginal = holdOriginal && !cropMode,
                            busy = rendering || saving,
                            state = viewerState,
                            cropMode = cropMode,
                            crop = CropBox(adjustments.cropLeft, adjustments.cropTop, adjustments.cropRight, adjustments.cropBottom),
                            cropAspect = adjustments.cropAspect,
                            onCropChange = { b ->
                                editAdjustments { it.copy(cropLeft = b.left, cropTop = b.top, cropRight = b.right, cropBottom = b.bottom) }
                            }
                        ) {
                            EmptyStageHint(
                                title = "Open a photo",
                                subtitle = "Click to start grading · scroll to zoom · drag to pan",
                                icon = Icons.Rounded.AddPhotoAlternate,
                                onClick = { pickSingle() }
                            )
                        }
                        if (previewImage != null && !cropMode) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconOrb(Icons.Rounded.BarChart, "Histogram", { showHistogram = !showHistogram }, active = showHistogram)
                                IconOrb(Icons.Rounded.Compare, "Split compare", { compare = !compare }, active = compare)
                                HoldOrb(Icons.Rounded.Visibility, "Hold to see original", { holdOriginal = it })
                            }
                        }
                    } else {
                        BatchStage(
                            files = bulkFiles,
                            images = bulkImages,
                            presetName = selectedPreset.name,
                            processing = isProcessingBulk,
                            completed = bulkCompleted,
                            onPick = { pickBulk() }
                        )
                    }
                }

                Spacer(Modifier.width(20.dp))

                // -------------------------------------------------------- Inspector
                GlassPanel(
                    modifier = Modifier
                        .width(410.dp)
                        .fillMaxHeight(),
                    glow = Studio.Violet.copy(alpha = 0.5f),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    AnimatedVisibility(
                        visible = mode == 0 && showHistogram && previewImage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column {
                            SectionLabel("Histogram")
                            Spacer(Modifier.height(8.dp))
                            HistogramView(
                                histogram = histogram,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(96.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.35f))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                    .padding(8.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                    ToolDock(
                        category = category,
                        onCategoryChange = { category = it },
                        presets = presets,
                        selectedPresetId = selectedPreset.id,
                        presetThumbs = presetThumbs,
                        onSelectPreset = { choosePreset(it) },
                        adjustments = adjustments,
                        onUpdate = { transform -> editAdjustments(transform) },
                        frameAspect = singleBase?.let {
                            val (fw, fh) = ImageEngine.orientedSize(it.width, it.height, adjustments.rotation)
                            fw.toFloat() / fh
                        } ?: 1f,
                        modifier = Modifier.weight(1f),
                        contentHeight = null,
                        onImportCube = { importCube() }
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (mode == 0) {
                            GlowButton(
                                text = if (singleFile == null) "Open photo" else "Replace",
                                icon = Icons.Rounded.AddPhotoAlternate,
                                primary = false,
                                onClick = { pickSingle() },
                                modifier = Modifier.weight(1f)
                            )
                            GlowButton(
                                text = if (saving) "Exporting…" else "Export",
                                icon = Icons.Rounded.Save,
                                enabled = singleFile != null,
                                loading = saving,
                                onClick = { saveSingle() },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            GlowButton(
                                text = "Select photos",
                                icon = Icons.Rounded.Collections,
                                primary = false,
                                enabled = !isProcessingBulk,
                                onClick = { pickBulk() },
                                modifier = Modifier.weight(1f)
                            )
                            GlowButton(
                                text = if (isProcessingBulk) "$bulkCompleted/${bulkFiles.size}" else "Export all",
                                icon = Icons.Rounded.Save,
                                enabled = bulkFiles.isNotEmpty(),
                                loading = isProcessingBulk,
                                onClick = { exportBulk() },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = explorerMode != null,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            val multi = (explorerMode ?: lastExplorerMode) == 1
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xF206060B), Color(0xFA030306))))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .onPreviewKeyEvent { e ->
                        if (e.key == Key.Escape && e.type == KeyEventType.KeyUp) {
                            explorerMode = null
                            true
                        } else false
                    }
                    .padding(horizontal = 28.dp, vertical = 22.dp)
            ) {
                ImageExplorer(
                    images = libraryImages,
                    loading = libraryLoading,
                    multiSelect = multi,
                    maxSelection = 500,
                    loadThumbnail = loadThumb,
                    onOpen = { picked ->
                        explorerMode = null
                        val files = picked.map { File(it.key) }
                        if (multi) {
                            mode = 1
                            openBulk(files)
                        } else {
                            files.firstOrNull()?.let {
                                mode = 0
                                openSingle(it)
                            }
                        }
                    },
                    onClose = { explorerMode = null },
                    title = if (multi) "Select photos for batch" else "Open a photo",
                    actions = {
                        Text(
                            libraryRoots.joinToString(" · ") { it.name.ifBlank { it.absolutePath } },
                            color = Studio.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        SmallPill("+ Add folder", { addLibraryFolder() })
                        Spacer(Modifier.width(8.dp))
                        SmallPill("Refresh", { scanLibrary() })
                        Spacer(Modifier.width(8.dp))
                        SmallPill("Browse files…", {
                            if (multi) {
                                val files = browseBulk()
                                if (files.isNotEmpty()) {
                                    explorerMode = null
                                    mode = 1
                                    openBulk(files)
                                }
                            } else {
                                browseSingle()?.let {
                                    explorerMode = null
                                    mode = 0
                                    openSingle(it)
                                }
                            }
                        })
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = exportMode != null,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 }
        ) {
            val multi = (exportMode ?: lastExportMode) == 1
            val home = File(System.getProperty("user.home"))
            val places = remember(singleFile, bulkFiles, multi) {
                buildList {
                    val source = if (multi) bulkFiles.firstOrNull()?.parentFile else singleFile?.parentFile
                    if (source != null) add("Photo's folder" to source)
                    add("Home" to home)
                    listOf("Pictures", "Desktop", "Downloads", "Documents").forEach { n ->
                        val d = File(home, n)
                        if (d.isDirectory) add(n to d)
                    }
                }.distinctBy { it.second.absolutePath }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xF206060B), Color(0xFA030306))))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                ExportPanel(
                    title = if (multi) "Export batch" else "Export photo",
                    subtitle = if (multi) "${bulkFiles.size} photos · ${selectedPreset.name}"
                    else "${singleFile?.name ?: ""} · ${selectedPreset.name}",
                    options = exportOptions,
                    onOptionsChange = { exportOptions = it },
                    nameLabel = if (multi) "Name prefix" else "File name",
                    namePlaceholder = if (multi) "Optional, e.g. edited_" else "edited_photo",
                    destinationLabel = "Save to folder",
                    preview = if (multi) bulkImages.firstOrNull() else previewImage,
                    exporting = if (multi) isProcessingBulk else saving,
                    exportEnabled = if (multi) bulkFiles.isNotEmpty() && !isProcessingBulk else singleFile != null && !saving,
                    exportText = if (multi) "Export ${bulkFiles.size} photos" else "Export photo",
                    onExport = { if (multi) doExportBulk() else doExportSingle() },
                    onClose = { exportMode = null },
                    modifier = Modifier.widthIn(max = 760.dp)
                ) {
                    FolderBrowser(
                        current = exportDir,
                        onNavigate = { exportDir = it },
                        places = places
                    )
                }
            }
        }

        AboutPanel(
            visible = showAbout,
            version = System.getProperty("jpackage.app-version") ?: "dev",
            onEmail = {
                runCatching { java.awt.Desktop.getDesktop().mail(java.net.URI("mailto:${DeveloperInfo.EMAIL}?subject=LUT%20Studio")) }
                    .onFailure { statusMessage = "No email app found" }
            },
            onPhone = {
                runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI("tel:${DeveloperInfo.phoneDigits}")) }
                    .onFailure { statusMessage = "No calling app found — use the copy button" }
            },
            onCopied = { statusMessage = it },
            onDismiss = { showAbout = false }
        )

        StatusToast(
            message = statusMessage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        )
    }
}

@Composable
private fun BatchStage(
    files: List<File>,
    images: List<ImageBitmap>,
    presetName: String,
    processing: Boolean,
    completed: Int,
    onPick: () -> Unit
) {
    GlassPanel(
        modifier = Modifier.fillMaxSize(),
        corner = 28.dp,
        glow = Studio.Violet.copy(alpha = 0.4f),
        contentPadding = PaddingValues(20.dp)
    ) {
        if (files.isEmpty()) {
            EmptyStageHint(
                title = "Batch grading",
                subtitle = "Select many photos and apply one look in full resolution",
                icon = Icons.Rounded.Collections,
                onClick = onPick
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${files.size} photos", color = Studio.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("Look: $presetName · live preview of your settings", color = Studio.TextSecondary, fontSize = 13.sp)
                }
                if (files.size > images.size) GlassChip("+${files.size - images.size} MORE")
            }
            Spacer(Modifier.height(16.dp))
            if (processing && files.isNotEmpty()) {
                GlowProgressBar(completed.toFloat() / files.size)
                Spacer(Modifier.height(8.dp))
                Text("Rendering $completed of ${files.size}", color = Studio.TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(180.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(images) { index, img ->
                    val done = processing && index < completed
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .neonGlow(if (done) Studio.Cyan else Studio.Violet, 10.dp, 18.dp, 0.6f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    ) {
                        Image(img, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Text(
                            files.getOrNull(index)?.name ?: "",
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun resizeForExport(image: BufferedImage, options: ExportOptions): BufferedImage {
    val maxDim = options.size.maxDimension ?: return image
    return if (max(image.width, image.height) > maxDim) DesktopLut3DProcessor.scaleForPreview(image, maxDim) else image
}

/** Picks "<base>.<ext>", or "<base>_2.<ext>", "<base>_3.<ext>"… and reserves it so parallel exports never collide. */
private val reserveLock = Any()

private fun reserveUniqueFile(dir: File, base: String, ext: String): File = synchronized(reserveLock) {
    dir.mkdirs()
    var n = 1
    var candidate = File(dir, "$base.$ext")
    while (candidate.exists() || !candidate.createNewFile()) {
        n++
        candidate = File(dir, "${base}_$n.$ext")
    }
    candidate
}

private fun writeImage(image: BufferedImage, file: File, options: ExportOptions) {
    if (options.format == ExportFormat.JPEG) {
        val rgb = DesktopLut3DProcessor.toRgb(image)
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        try {
            val param = writer.defaultWriteParam
            param.compressionMode = ImageWriteParam.MODE_EXPLICIT
            param.compressionQuality = options.quality.coerceIn(1, 100) / 100f
            ImageIO.createImageOutputStream(file).use { out ->
                writer.output = out
                writer.write(null, IIOImage(rgb, null, null), param)
            }
        } finally {
            writer.dispose()
        }
    } else {
        ImageIO.write(image, "png", file)
    }
}
