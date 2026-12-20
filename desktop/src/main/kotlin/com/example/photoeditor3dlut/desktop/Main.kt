package com.example.photoeditor3dlut.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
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
        title = "3D LUT Photo Editor Pro"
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
    var presetThumbs by remember { mutableStateOf<Map<String, BufferedImage>>(emptyMap()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var showOriginal by remember { mutableStateOf(false) }
    var splitCompare by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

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

    fun generatePresetThumbnails(base: BufferedImage) {
        scope.launch(Dispatchers.Default) {
            val mini = DesktopLut3DProcessor.scaleForPreview(base, maxDimension = 140)
            val map = presets.associate { preset ->
                preset.id to DesktopLut3DProcessor.apply(mini, preset, AdjustmentParams())
            }
            withContext(Dispatchers.Main) { presetThumbs = map }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = {}, label = { Text("Single Studio") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = {}, label = { Text("Bulk Batch (${bulkFiles.size})") })
            }
        }
    ) { padding ->
        Row(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(1.4f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clipToBounds()
                        .background(Color(0xFF101014))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                if (zoom > 1f) {
                                    panOffset = Offset(panOffset.x + dragAmount.x, panOffset.y + dragAmount.y)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val activeImg = if (showOriginal) singleBase else singlePreview
                    if (splitCompare && singleBase != null && singlePreview != null) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                                Image(
                                    bitmap = singleBase!!.toComposeImageBitmap(),
                                    contentDescription = "Before",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                Text(
                                    "BEFORE",
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.width(2.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.5f)))
                            Box(modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                                Image(
                                    bitmap = singlePreview!!.toComposeImageBitmap(),
                                    contentDescription = "After",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                Text(
                                    "AFTER",
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    } else if (activeImg != null) {
                        Image(
                            bitmap = activeImg.toComposeImageBitmap(),
                            contentDescription = "Preview",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = panOffset.x,
                                    translationY = panOffset.y
                                ),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text("Pick a photo to open the 3D LUT Studio", color = Color.Gray)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF18181B),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Zoom ${String.format("%.1fx", zoom)}", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = zoom,
                            onValueChange = {
                                zoom = it
                                if (it == 1f) panOffset = Offset.Zero
                            },
                            valueRange = 1f..4f,
                            modifier = Modifier.width(120.dp)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Original", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = showOriginal, onCheckedChange = { showOriginal = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Split", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = splitCompare, onCheckedChange = { splitCompare = it })
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            val chooser = JFileChooser().apply {
                                fileFilter = FileNameExtensionFilter("3D LUT (.cube)", "cube")
                            }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                val file = chooser.selectedFile
                                runCatching {
                                    file.inputStream().use {
                                        Lut3DPresets.parseCube("custom_${System.currentTimeMillis()}", file.nameWithoutExtension, it)
                                    }
                                }.onSuccess { lut ->
                                    presets = presets + lut
                                    selectedPreset = lut
                                    refreshPreview()
                                    singleBase?.let { generatePresetThumbnails(it) }
                                    statusMessage = "Loaded .cube 3D LUT: ${lut.name}"
                                }.onFailure { err ->
                                    statusMessage = "Failed to load .cube: ${err.message}"
                                }
                            }
                        }) { Text("Import .cube") }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (tab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val chooser = JFileChooser().apply {
                                    fileFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "bmp")
                                }
                                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                    val file = chooser.selectedFile
                                    singleFile = file
                                    zoom = 1f
                                    panOffset = Offset.Zero
                                    scope.launch(Dispatchers.IO) {
                                        val loaded = ImageIO.read(file)
                                        val scaled = DesktopLut3DProcessor.scaleForPreview(loaded)
                                        withContext(Dispatchers.Main) {
                                            singleBase = scaled
                                            refreshPreview()
                                            generatePresetThumbnails(scaled)
                                        }
                                    }
                                }
                            }
                        ) { Text("Pick Photo") }

                        Button(
                            modifier = Modifier.weight(1f),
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
                        ) { Text("Save PNG") }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            enabled = !isProcessingBulk,
                            onClick = {
                                val chooser = JFileChooser().apply {
                                    isMultiSelectionEnabled = true
                                    fileFilter = FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "bmp")
                                }
                                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                    bulkFiles = chooser.selectedFiles.toList()
                                    statusMessage = "${bulkFiles.size} photos queued for batch 3D LUT"
                                }
                            }
                        ) { Text("Select Many") }

                        Button(
                            modifier = Modifier.weight(1f),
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

                statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("3D LUT Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = {
                        adjustments = AdjustmentParams()
                        selectedPreset = presets.first()
                        refreshPreview()
                    }) { Text("Reset") }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(presets, key = { it.id }) { preset ->
                        val isSelected = preset.id == selectedPreset.id
                        val thumb = presetThumbs[preset.id]
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.DarkGray,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedPreset = preset
                                    refreshPreview()
                                }
                                .padding(6.dp)
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.toComposeImageBitmap(),
                                    contentDescription = preset.name,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(preset.name, style = MaterialTheme.typography.labelSmall)
                        }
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
