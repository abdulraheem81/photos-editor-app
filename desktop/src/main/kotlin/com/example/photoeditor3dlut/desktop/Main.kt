package com.example.photoeditor3dlut.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "3D LUT Photo Editor (Desktop)"
    ) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            DesktopPhotoEditorApp()
        }
    }
}

@Composable
fun DesktopPhotoEditorApp() {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var presets by remember { mutableStateOf(Lut3DPresets.allPresets) }
    var selectedPreset by remember { mutableStateOf(presets.first()) }
    var adjustments by remember { mutableStateOf(AdjustmentParams()) }

    var singleFile by remember { mutableStateOf<File?>(null) }
    var singleBase by remember { mutableStateOf<BufferedImage?>(null) }
    var singlePreview by remember { mutableStateOf<BufferedImage?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var bulkFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var isProcessingBulk by remember { mutableStateOf(false) }
    var bulkCompleted by remember { mutableIntStateOf(0) }

    fun refreshPreview() {
        val base = singleBase ?: return
        scope.launch(Dispatchers.Default) {
            val edited = DesktopLut3DProcessor.apply(base, selectedPreset, adjustments)
            withContext(Dispatchers.Main) { singlePreview = edited }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = {}, label = { Text("Single") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = {}, label = { Text("Bulk (${bulkFiles.size})") })
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF18181B)),
                    contentAlignment = Alignment.Center
                ) {
                    val img = singlePreview
                    if (img != null) {
                        Image(
                            bitmap = img.toComposeImageBitmap(),
                            contentDescription = "Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text("Pick a photo to start editing")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onClick = {
                        val chooser = JFileChooser().apply {
                            fileFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "bmp")
                        }
                        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                            val file = chooser.selectedFile
                            singleFile = file
                            scope.launch(Dispatchers.IO) {
                                val loaded = ImageIO.read(file)
                                val scaled = DesktopLut3DProcessor.scaleForPreview(loaded)
                                withContext(Dispatchers.Main) {
                                    singleBase = scaled
                                    refreshPreview()
                                }
                            }
                        }
                    }) { Text("Pick Photo") }

                    Button(
                        enabled = singleFile != null,
                        onClick = {
                            val file = singleFile ?: return@Button
                            val chooser = JFileChooser().apply {
                                selectedFile = File(file.parentFile, "edited_${file.nameWithoutExtension}.png")
                            }
                            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                                val outFile = chooser.selectedFile
                                scope.launch(Dispatchers.Default) {
                                    val full = ImageIO.read(file)
                                    val edited = DesktopLut3DProcessor.apply(full, selectedPreset, adjustments)
                                    ImageIO.write(edited, "png", outFile)
                                    withContext(Dispatchers.Main) { statusMessage = "Saved to ${outFile.absolutePath}" }
                                }
                            }
                        }
                    ) { Text("Save") }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(
                        enabled = !isProcessingBulk,
                        onClick = {
                            val chooser = JFileChooser().apply {
                                isMultiSelectionEnabled = true
                                fileFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "bmp")
                            }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                bulkFiles = chooser.selectedFiles.toList()
                                statusMessage = "${bulkFiles.size} photos queued"
                            }
                        }
                    ) { Text("Select Many") }

                    Button(
                        enabled = bulkFiles.isNotEmpty() && !isProcessingBulk,
                        onClick = {
                            val chooser = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                val outDir = chooser.selectedFile
                                isProcessingBulk = true
                                bulkCompleted = 0
                                scope.launch(Dispatchers.Default) {
                                    bulkFiles.map { file ->
                                        async {
                                            val img = ImageIO.read(file)
                                            val edited = DesktopLut3DProcessor.apply(img, selectedPreset, adjustments)
                                            ImageIO.write(edited, "png", File(outDir, "edited_${file.nameWithoutExtension}.png"))
                                            withContext(Dispatchers.Main) { bulkCompleted += 1 }
                                        }
                                    }.awaitAll()
                                    withContext(Dispatchers.Main) {
                                        isProcessingBulk = false
                                        statusMessage = "Batch complete: ${bulkFiles.size} saved to ${outDir.absolutePath}"
                                    }
                                }
                            }
                        }
                    ) { Text(if (isProcessingBulk) "Processing..." else "Export All") }
                }

                if (isProcessingBulk && bulkFiles.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { bulkCompleted.toFloat() / bulkFiles.size.toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("$bulkCompleted / ${bulkFiles.size} completed")
                }
            }

            statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            Text("3D LUT Presets", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = preset.id == selectedPreset.id,
                        onClick = {
                            selectedPreset = preset
                            refreshPreview()
                        },
                        label = { Text(preset.name) }
                    )
                }
            }

            DesktopSlider("Filter Intensity", adjustments.intensity, 0f..1f) {
                adjustments = adjustments.copy(intensity = it); refreshPreview()
            }
            DesktopSlider("Exposure", adjustments.exposure, -1.5f..1.5f) {
                adjustments = adjustments.copy(exposure = it); refreshPreview()
            }
            DesktopSlider("Contrast", adjustments.contrast, 0.5f..1.5f) {
                adjustments = adjustments.copy(contrast = it); refreshPreview()
            }
            DesktopSlider("Saturation", adjustments.saturation, 0f..2f) {
                adjustments = adjustments.copy(saturation = it); refreshPreview()
            }
            DesktopSlider("Warmth", adjustments.warmth, -1f..1f) {
                adjustments = adjustments.copy(warmth = it); refreshPreview()
            }
        }
    }
}

@Composable
private fun DesktopSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.bodySmall)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
