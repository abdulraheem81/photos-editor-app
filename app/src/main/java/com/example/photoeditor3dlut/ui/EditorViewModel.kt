package com.example.photoeditor3dlut.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.graphics.ImageBitmap
import com.example.photoeditor3dlut.ads.AdsManager
import com.example.photoeditor3dlut.data.BulkResult
import com.example.photoeditor3dlut.data.MediaLibrary
import com.example.photoeditor3dlut.data.PhotoRepository
import com.example.photoeditor3dlut.filter.AdjustmentParams
import com.example.photoeditor3dlut.filter.Histogram
import com.example.photoeditor3dlut.filter.ImageEngine
import com.example.photoeditor3dlut.filter.Lut3D
import com.example.photoeditor3dlut.filter.Lut3DPresets
import com.example.photoeditor3dlut.filter.Lut3DProcessor
import com.example.photoeditor3dlut.ui.studio.EditHistory
import com.example.photoeditor3dlut.ui.studio.ExplorerImage
import com.example.photoeditor3dlut.ui.studio.ExportOptions
import com.example.photoeditor3dlut.ui.studio.sanitizeFileName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val presets: List<Lut3D> = Lut3DPresets.allPresets,
    val selectedPreset: Lut3D = Lut3DPresets.allPresets.first(),
    val adjustments: AdjustmentParams = AdjustmentParams(),
    val presetThumbs: Map<String, Bitmap> = emptyMap(),
    // Single photo mode
    val singleUri: Uri? = null,
    val singleOriginal: Bitmap? = null,
    val baseWidth: Int = 0,
    val baseHeight: Int = 0,
    /** True while the Crop tool is open: the preview shows the whole frame with the crop box on top. */
    val cropEditing: Boolean = false,
    val singlePreview: Bitmap? = null,
    val histogram: Histogram? = null,
    val isRendering: Boolean = false,
    val isSavingSingle: Boolean = false,
    val singleMessage: String? = null,
    // Bulk mode
    val bulkUris: List<Uri> = emptyList(),
    val bulkPreviews: List<Bitmap> = emptyList(),
    val isProcessingBulk: Boolean = false,
    val bulkCompleted: Int = 0,
    val bulkTotal: Int = 0,
    val bulkResults: List<BulkResult> = emptyList(),
    val bulkMessage: String? = null,
    // Built-in photo explorer
    val libraryImages: List<ExplorerImage> = emptyList(),
    val libraryLoading: Boolean = false,
    val libraryAccess: Boolean = false,
    val libraryPartial: Boolean = false,
    // Export
    val exportOptions: ExportOptions = ExportOptions(),
    val exportAlbum: String = PhotoRepository.DEFAULT_ALBUM
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PhotoRepository(application.applicationContext)
    val library = MediaLibrary(application.applicationContext)
    val ads = AdsManager(application)

    /** Undo / redo of look + adjustments (including crop). */
    val history = EditHistory<Pair<Lut3D, AdjustmentParams>>()
    private fun snapshot() = _uiState.value.selectedPreset to _uiState.value.adjustments

    /** Emits after every successful export (the UI shows an interstitial, rate-limited). */
    private val _exportFinished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val exportFinished: SharedFlow<Unit> = _exportFinished.asSharedFlow()
    private var libraryJob: Job? = null

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var singleBase: Bitmap? = null
    private var bulkBase: List<Bitmap> = emptyList()
    private var thumbSource: Triple<IntArray, Int, Int>? = null

    private var previewJob: Job? = null
    private var bulkPreviewJob: Job? = null
    private var thumbJob: Job? = null

    init {
        ads.initialize()
        // Preview every look on a synthetic sunset until the user opens a photo.
        val w = 168
        val h = 120
        thumbSource = Triple(ImageEngine.sampleScene(w, h), w, h)
        renderPresetThumbs()
    }

    /** Re-reads permission state and (if allowed) the photo library. */
    fun refreshLibrary() {
        val access = library.hasAccess()
        _uiState.update { it.copy(libraryAccess = access, libraryPartial = library.isPartialAccess()) }
        if (!access) return
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            _uiState.update { it.copy(libraryLoading = true) }
            val images = runCatching { library.queryImages() }.getOrDefault(emptyList())
            _uiState.update { it.copy(libraryImages = images, libraryLoading = false) }
        }
    }

    suspend fun libraryThumbnail(image: ExplorerImage, sizePx: Int): ImageBitmap? = library.thumbnail(image, sizePx)

    fun selectSinglePhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(singleUri = uri, singleMessage = null, isRendering = true) }
            val base = runCatching { repository.loadBitmap(uri, maxDimension = 1440) }.getOrElse { err ->
                _uiState.update { it.copy(isRendering = false, singleMessage = "Could not open photo: ${err.message}") }
                return@launch
            }
            singleBase = base
            _uiState.update { it.copy(singleOriginal = base, baseWidth = base.width, baseHeight = base.height) }
            renderSinglePreview()
            withContext(Dispatchers.Default) {
                val mini = Lut3DProcessor.createThumbnail(base, 200)
                thumbSource = Triple(Lut3DProcessor.pixelsOf(mini), mini.width, mini.height)
            }
            renderPresetThumbs()
        }
    }

    fun selectBulkPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    bulkUris = uris,
                    bulkResults = emptyList(),
                    bulkCompleted = 0,
                    bulkTotal = uris.size,
                    bulkMessage = "${uris.size} photos queued for batch editing"
                )
            }
            bulkBase = withContext(Dispatchers.IO) {
                uris.take(12).mapNotNull { uri ->
                    runCatching { repository.loadBitmap(uri, maxDimension = 360) }.getOrNull()
                }
            }
            _uiState.update { it.copy(bulkPreviews = bulkBase) }
            renderBulkPreviews()
        }
    }

    fun selectPreset(preset: Lut3D) {
        if (preset.id == _uiState.value.selectedPreset.id) return
        history.record(snapshot(), merge = false)
        _uiState.update { it.copy(selectedPreset = preset) }
        renderAll()
    }

    fun updateAdjustments(transform: (AdjustmentParams) -> AdjustmentParams) {
        val old = _uiState.value.adjustments
        val new = transform(old)
        if (new == old) return
        history.record(snapshot())
        _uiState.update { it.copy(adjustments = new) }
        // While cropping, the preview shows the whole frame: moving the crop box needs no re-render.
        val onlyCropMoved = old.copy(
            cropLeft = new.cropLeft, cropTop = new.cropTop, cropRight = new.cropRight,
            cropBottom = new.cropBottom, cropAspect = new.cropAspect
        ) == new
        if (_uiState.value.cropEditing && onlyCropMoved) renderBulkPreviews() else renderAll()
    }

    fun resetAdjustments() {
        history.record(snapshot(), merge = false)
        _uiState.update { it.copy(adjustments = AdjustmentParams(), singleMessage = "All adjustments reset") }
        renderAll()
    }

    fun undo() {
        val (preset, adj) = history.undo(snapshot()) ?: return
        _uiState.update { it.copy(selectedPreset = preset, adjustments = adj) }
        renderAll()
    }

    fun redo() {
        val (preset, adj) = history.redo(snapshot()) ?: return
        _uiState.update { it.copy(selectedPreset = preset, adjustments = adj) }
        renderAll()
    }

    /** The Crop tool shows the uncropped frame; other tools show the cropped result. */
    fun setCropEditing(editing: Boolean) {
        if (_uiState.value.cropEditing == editing) return
        _uiState.update { it.copy(cropEditing = editing) }
        renderSinglePreview()
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(singleMessage = message, bulkMessage = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(singleMessage = null, bulkMessage = null) }
    }

    private fun renderAll() {
        renderSinglePreview()
        renderBulkPreviews()
    }

    private fun renderSinglePreview() {
        val base = singleBase ?: return
        val state = _uiState.value
        previewJob?.cancel()
        _uiState.update { it.copy(isRendering = true) }
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            val includeCrop = !state.cropEditing
            val edited = Lut3DProcessor.apply(base, state.selectedPreset, state.adjustments, includeCrop) { isActive }
            // The "before" image gets the same crop/rotation so the compare view lines up.
            val original = Lut3DProcessor.geometry(base, state.adjustments, includeCrop)
            val hist = Lut3DProcessor.histogram(edited)
            ensureActive()
            _uiState.update { it.copy(singlePreview = edited, singleOriginal = original, histogram = hist, isRendering = false) }
        }
    }

    private fun renderBulkPreviews() {
        if (bulkBase.isEmpty()) return
        val state = _uiState.value
        val sources = bulkBase
        bulkPreviewJob?.cancel()
        bulkPreviewJob = viewModelScope.launch(Dispatchers.Default) {
            delay(60) // let fast slider drags settle
            val edited = sources.map { Lut3DProcessor.apply(it, state.selectedPreset, state.adjustments) { isActive } }
            ensureActive()
            _uiState.update { it.copy(bulkPreviews = edited) }
        }
    }

    private fun renderPresetThumbs() {
        val (px, w, h) = thumbSource ?: return
        val presets = _uiState.value.presets
        thumbJob?.cancel()
        thumbJob = viewModelScope.launch(Dispatchers.Default) {
            val map = LinkedHashMap<String, Bitmap>()
            for (preset in presets) {
                ensureActive()
                val out = ImageEngine.process(px, w, h, preset, AdjustmentParams()) { isActive }
                map[preset.id] = Lut3DProcessor.fromPixels(out, w, h)
            }
            _uiState.update { it.copy(presetThumbs = map) }
        }
    }

    fun setExportOptions(options: ExportOptions) {
        _uiState.update { it.copy(exportOptions = options) }
    }

    fun setExportAlbum(album: String) {
        _uiState.update { it.copy(exportAlbum = album) }
    }

    /** Suggested file name for a single export, e.g. LUTStudio_20261220_153012. */
    fun defaultExportName(): String =
        "LUTStudio_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    fun saveSinglePhoto(onDone: (Boolean) -> Unit = {}) {
        val uri = _uiState.value.singleUri ?: return
        val state = _uiState.value
        val options = state.exportOptions
        val name = sanitizeFileName(options.name, defaultExportName())
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingSingle = true, singleMessage = null) }
            val result = runCatching {
                val edited = repository.renderForExport(uri, state.selectedPreset, state.adjustments, options)
                repository.saveBitmap(edited, name, state.exportAlbum, options.format, options.quality)
                edited.recycle()
            }
            _uiState.update {
                it.copy(
                    isSavingSingle = false,
                    singleMessage = if (result.isSuccess) {
                        "Exported $name.${options.format.extension} to ${state.exportAlbum.trim('/')}"
                    } else {
                        "Export failed: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
            if (result.isSuccess) _exportFinished.tryEmit(Unit)
            onDone(result.isSuccess)
        }
    }

    fun runBulkExport() {
        val state = _uiState.value
        if (state.bulkUris.isEmpty() || state.isProcessingBulk) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessingBulk = true,
                    bulkCompleted = 0,
                    bulkTotal = state.bulkUris.size,
                    bulkResults = emptyList(),
                    bulkMessage = "Applying ${state.selectedPreset.name} to ${state.bulkUris.size} photos..."
                )
            }

            val results = repository.processBulk(
                uris = state.bulkUris,
                lut = state.selectedPreset,
                adjustments = state.adjustments,
                options = state.exportOptions.copy(name = state.exportOptions.name.trim()),
                album = state.exportAlbum
            ) { completed, total ->
                _uiState.update { it.copy(bulkCompleted = completed, bulkTotal = total) }
            }

            val successCount = results.count { it.savedUri != null }
            if (successCount > 0) _exportFinished.tryEmit(Unit)
            val failCount = results.size - successCount
            _uiState.update {
                it.copy(
                    isProcessingBulk = false,
                    bulkResults = results,
                    bulkMessage = "Done: $successCount saved to ${state.exportAlbum.trim('/')}" +
                        if (failCount > 0) " ($failCount failed)" else ""
                )
            }
        }
    }

    fun importCubeLut(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        Lut3DPresets.parseCube(
                            id = "custom_${System.currentTimeMillis()}",
                            name = "Custom .cube",
                            input = stream
                        )
                    } ?: error("Cannot open .cube file")
                }
            }
            result.onSuccess { lut ->
                _uiState.update {
                    it.copy(
                        presets = it.presets + lut,
                        selectedPreset = lut,
                        singleMessage = "Imported 3D LUT ${lut.name} (${lut.size}³)"
                    )
                }
                renderAll()
                renderPresetThumbs()
            }.onFailure { err ->
                _uiState.update { it.copy(singleMessage = "LUT import failed: ${err.message}") }
            }
        }
    }
}
