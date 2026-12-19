package com.example.photoeditor3dlut.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.photoeditor3dlut.data.BulkResult
import com.example.photoeditor3dlut.data.PhotoRepository
import com.example.photoeditor3dlut.filter.AdjustmentParams
import com.example.photoeditor3dlut.filter.Lut3D
import com.example.photoeditor3dlut.filter.Lut3DPresets
import com.example.photoeditor3dlut.filter.Lut3DProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val presets: List<Lut3D> = Lut3DPresets.allPresets,
    val selectedPreset: Lut3D = Lut3DPresets.allPresets.first(),
    val adjustments: AdjustmentParams = AdjustmentParams(),
    // Single photo mode
    val singleUri: Uri? = null,
    val singlePreview: Bitmap? = null,
    val isSavingSingle: Boolean = false,
    val singleMessage: String? = null,
    // Bulk mode
    val bulkUris: List<Uri> = emptyList(),
    val bulkPreviews: List<Bitmap> = emptyList(),
    val isProcessingBulk: Boolean = false,
    val bulkCompleted: Int = 0,
    val bulkTotal: Int = 0,
    val bulkResults: List<BulkResult> = emptyList(),
    val bulkMessage: String? = null
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PhotoRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var singleBaseThumbnail: Bitmap? = null
    private var previewJob: Job? = null

    fun selectSinglePhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(singleUri = uri, singleMessage = null) }
            singleBaseThumbnail = repository.loadBitmap(uri, maxDimension = 1080)
            renderSinglePreview()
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
            val thumbs = withContext(Dispatchers.IO) {
                uris.take(12).mapNotNull { uri ->
                    runCatching { repository.loadBitmap(uri, maxDimension = 300) }.getOrNull()
                }
            }
            _uiState.update { it.copy(bulkPreviews = thumbs) }
        }
    }

    fun selectPreset(preset: Lut3D) {
        _uiState.update { it.copy(selectedPreset = preset) }
        renderSinglePreview()
    }

    fun updateAdjustments(transform: (AdjustmentParams) -> AdjustmentParams) {
        _uiState.update { it.copy(adjustments = transform(it.adjustments)) }
        renderSinglePreview()
    }

    fun resetAdjustments() {
        _uiState.update { it.copy(adjustments = AdjustmentParams()) }
        renderSinglePreview()
    }

    private fun renderSinglePreview() {
        val base = singleBaseThumbnail ?: return
        val state = _uiState.value
        previewJob?.cancel()
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            val edited = Lut3DProcessor.apply(base, state.selectedPreset, state.adjustments)
            _uiState.update { it.copy(singlePreview = edited) }
        }
    }

    fun saveSinglePhoto() {
        val uri = _uiState.value.singleUri ?: return
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingSingle = true, singleMessage = null) }
            val result = runCatching {
                val full = repository.loadBitmap(uri)
                val edited = withContext(Dispatchers.Default) {
                    Lut3DProcessor.apply(full, state.selectedPreset, state.adjustments)
                }
                if (edited !== full) full.recycle()
                repository.saveBitmap(edited, "edit_${System.currentTimeMillis()}")
                edited.recycle()
            }
            _uiState.update {
                it.copy(
                    isSavingSingle = false,
                    singleMessage = if (result.isSuccess) {
                        "Saved to Pictures/PhotoEditor3DLut"
                    } else {
                        "Save failed: ${result.exceptionOrNull()?.message}"
                    }
                )
            }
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
                adjustments = state.adjustments
            ) { completed, total ->
                _uiState.update { it.copy(bulkCompleted = completed, bulkTotal = total) }
            }

            val successCount = results.count { it.savedUri != null }
            val failCount = results.size - successCount
            _uiState.update {
                it.copy(
                    isProcessingBulk = false,
                    bulkResults = results,
                    bulkMessage = "Done: $successCount saved to Pictures/PhotoEditor3DLut/Batch" +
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
                        singleMessage = "Imported 3D LUT (${lut.size}x${lut.size}x${lut.size})"
                    )
                }
                renderSinglePreview()
            }.onFailure { err ->
                _uiState.update { it.copy(singleMessage = "LUT import failed: ${err.message}") }
            }
        }
    }
}
