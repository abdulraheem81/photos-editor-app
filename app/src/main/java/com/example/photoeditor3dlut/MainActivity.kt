package com.example.photoeditor3dlut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.photoeditor3dlut.filter.AdjustmentParams
import com.example.photoeditor3dlut.filter.Lut3D
import com.example.photoeditor3dlut.ui.EditorUiState
import com.example.photoeditor3dlut.ui.EditorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PhotoEditorApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorApp(viewModel: EditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    val singlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.selectSinglePhoto(uri)
    }

    val bulkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.selectBulkPhotos(uris)
    }

    val cubePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCubeLut(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("3D LUT Photo Editor", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { cubePicker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.FileOpen, contentDescription = "Import .cube LUT")
                    }
                    IconButton(onClick = { viewModel.resetAdjustments() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset adjustments")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Photo, contentDescription = null) },
                    label = { Text("Single") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Collections, contentDescription = null) },
                    label = { Text("Bulk (${state.bulkUris.size})") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (selectedTab == 0) {
                SingleEditorScreen(
                    state = state,
                    onPickPhoto = {
                        singlePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSavePhoto = { viewModel.saveSinglePhoto() },
                    onSelectPreset = { viewModel.selectPreset(it) },
                    onUpdateAdjustments = { viewModel.updateAdjustments(it) }
                )
            } else {
                BulkEditorScreen(
                    state = state,
                    onPickPhotos = {
                        bulkPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRunBulk = { viewModel.runBulkExport() },
                    onSelectPreset = { viewModel.selectPreset(it) },
                    onUpdateAdjustments = { viewModel.updateAdjustments(it) }
                )
            }
        }
    }
}

@Composable
private fun SingleEditorScreen(
    state: EditorUiState,
    onPickPhoto: () -> Unit,
    onSavePhoto: () -> Unit,
    onSelectPreset: (Lut3D) -> Unit,
    onUpdateAdjustments: ((AdjustmentParams) -> AdjustmentParams) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF18181B))
                .clickable { onPickPhoto() },
            contentAlignment = Alignment.Center
        ) {
            val preview = state.singlePreview
            if (preview != null) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Edited preview",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Tap to pick a photo", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = onPickPhoto,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pick Photo")
            }
            Button(
                onClick = onSavePhoto,
                enabled = state.singleUri != null && !state.isSavingSingle,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (state.isSavingSingle) "Saving..." else "Save")
            }
        }

        state.singleMessage?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        PresetStrip(
            presets = state.presets,
            selected = state.selectedPreset,
            onSelect = onSelectPreset
        )

        AdjustmentSliders(
            adjustments = state.adjustments,
            onUpdate = onUpdateAdjustments
        )
    }
}

@Composable
private fun BulkEditorScreen(
    state: EditorUiState,
    onPickPhotos: () -> Unit,
    onRunBulk: () -> Unit,
    onSelectPreset: (Lut3D) -> Unit,
    onUpdateAdjustments: ((AdjustmentParams) -> AdjustmentParams) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF18181B),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (state.bulkUris.isEmpty()) "No photos selected"
                    else "${state.bulkUris.size} photos ready for batch 3D LUT processing",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(10.dp))
                if (state.bulkPreviews.isNotEmpty()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.bulkPreviews) { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = onPickPhotos,
                enabled = !state.isProcessingBulk,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Collections, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Select Many")
            }
            Button(
                onClick = onRunBulk,
                enabled = state.bulkUris.isNotEmpty() && !state.isProcessingBulk,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (state.isProcessingBulk) "Processing..." else "Export All")
            }
        }

        if (state.isProcessingBulk && state.bulkTotal > 0) {
            LinearProgressIndicator(
                progress = { state.bulkCompleted.toFloat() / state.bulkTotal.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${state.bulkCompleted} / ${state.bulkTotal} completed",
                style = MaterialTheme.typography.bodySmall
            )
        }

        state.bulkMessage?.let { msg ->
            Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        PresetStrip(
            presets = state.presets,
            selected = state.selectedPreset,
            onSelect = onSelectPreset
        )

        AdjustmentSliders(
            adjustments = state.adjustments,
            onUpdate = onUpdateAdjustments
        )
    }
}

@Composable
private fun PresetStrip(
    presets: List<Lut3D>,
    selected: Lut3D,
    onSelect: (Lut3D) -> Unit
) {
    Text("3D LUT Presets", style = MaterialTheme.typography.titleSmall)
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(presets, key = { it.id }) { preset ->
            val isSelected = preset.id == selected.id
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(preset) },
                label = { Text(preset.name) },
                modifier = if (isSelected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                }
            )
        }
    }
}

@Composable
private fun AdjustmentSliders(
    adjustments: AdjustmentParams,
    onUpdate: ((AdjustmentParams) -> AdjustmentParams) -> Unit
) {
    LabeledSlider("Filter Intensity", adjustments.intensity, 0f..1f) { v ->
        onUpdate { it.copy(intensity = v) }
    }
    LabeledSlider("Exposure", adjustments.exposure, -1.5f..1.5f) { v ->
        onUpdate { it.copy(exposure = v) }
    }
    LabeledSlider("Contrast", adjustments.contrast, 0.5f..1.5f) { v ->
        onUpdate { it.copy(contrast = v) }
    }
    LabeledSlider("Saturation", adjustments.saturation, 0f..2f) { v ->
        onUpdate { it.copy(saturation = v) }
    }
    LabeledSlider("Warmth", adjustments.warmth, -1f..1f) { v ->
        onUpdate { it.copy(warmth = v) }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.bodySmall)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
