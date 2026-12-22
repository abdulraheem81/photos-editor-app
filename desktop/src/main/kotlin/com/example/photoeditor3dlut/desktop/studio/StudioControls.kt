package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.photoeditor3dlut.desktop.AdjustmentParams
import com.example.photoeditor3dlut.desktop.LookCategories
import com.example.photoeditor3dlut.desktop.Lut3D
import kotlin.math.roundToInt

val ToolTabs: List<TabItem> = listOf(
    TabItem(ToolCategory.LOOKS.label, Icons.Rounded.AutoAwesome),
    TabItem(ToolCategory.CROP.label, Icons.Rounded.Crop),
    TabItem(ToolCategory.LIGHT.label, Icons.Rounded.WbSunny),
    TabItem(ToolCategory.COLOR.label, Icons.Rounded.Palette),
    TabItem(ToolCategory.EFFECTS.label, Icons.Rounded.Flare),
    TabItem(ToolCategory.LENS.label, Icons.Rounded.Camera)
)

/**
 * The editing dock: category tabs + the controls of the selected category.
 */
@Composable
fun ToolDock(
    category: ToolCategory,
    onCategoryChange: (ToolCategory) -> Unit,
    presets: List<Lut3D>,
    selectedPresetId: String,
    presetThumbs: Map<String, ImageBitmap>,
    onSelectPreset: (Lut3D) -> Unit,
    adjustments: AdjustmentParams,
    onUpdate: ((AdjustmentParams) -> AdjustmentParams) -> Unit,
    modifier: Modifier = Modifier,
    contentHeight: Dp? = 200.dp,
    onImportCube: (() -> Unit)? = null,
    isLocked: (Lut3D) -> Boolean = { false },
    onLockedSelect: (Lut3D) -> Unit = {},
    frameAspect: Float = 1f
) {
    Column(modifier.fillMaxWidth()) {
        SegmentedTabs(
            items = ToolTabs,
            selectedIndex = category.ordinal,
            onSelect = { onCategoryChange(ToolCategory.entries[it]) },
            height = 52.dp,
            compact = true
        )
        Spacer(Modifier.height(12.dp))
        Crossfade(
            targetState = category,
            animationSpec = tween(260),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (contentHeight != null) Modifier.height(contentHeight) else Modifier.weight(1f)),
            label = "toolContent"
        ) { cat ->
            when (cat) {
                ToolCategory.LOOKS -> LooksControls(presets, selectedPresetId, presetThumbs, onSelectPreset, adjustments, onUpdate, onImportCube, isLocked, onLockedSelect)
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (cat == ToolCategory.CROP) CropControls(adjustments, onUpdate, frameAspect)
                    else SliderSet(cat, adjustments, onUpdate)
                }
            }
        }
    }
}

@Composable
private fun LooksControls(
    presets: List<Lut3D>,
    selectedPresetId: String,
    presetThumbs: Map<String, ImageBitmap>,
    onSelectPreset: (Lut3D) -> Unit,
    adjustments: AdjustmentParams,
    onUpdate: ((AdjustmentParams) -> AdjustmentParams) -> Unit,
    onImportCube: (() -> Unit)?,
    isLocked: (Lut3D) -> Boolean,
    onLockedSelect: (Lut3D) -> Unit
) {
    // Photography subject filter (null = all looks)
    var category by remember { mutableStateOf<String?>(null) }
    val categories = remember(presets) {
        val present = presets.map { it.category }.distinct()
        LookCategories.ordered.filter { it in present } + present.filter { it !in LookCategories.ordered }
    }
    val counts = remember(presets) { presets.groupingBy { it.category }.eachCount() }
    val visible = remember(presets, category) {
        if (category == null) presets else presets.filter { it.category == category }
    }
    // A newly imported .cube (or any look outside the filter) shows the full list again.
    LaunchedEffect(selectedPresetId) {
        val cat = category
        if (cat != null && presets.firstOrNull { it.id == selectedPresetId }?.category != cat) category = null
    }

    val listState = rememberLazyListState()
    val selectedIndex = visible.indexOfFirst { it.id == selectedPresetId }
    LaunchedEffect(selectedIndex, category) {
        listState.scrollToItem(if (selectedIndex >= 0) (selectedIndex - 1).coerceAtLeast(0) else 0)
    }
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            item(key = "__all") {
                FilterPill("All · ${presets.size}", category == null) { category = null }
            }
            items(categories, key = { it }) { cat ->
                FilterPill("$cat · ${counts[cat] ?: 0}", category == cat) { category = cat }
            }
            if (onImportCube != null) {
                item(key = "__import") { SmallPill("+ Import .cube", onImportCube) }
            }
        }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
        ) {
            itemsIndexed(visible, key = { _, p -> p.id }) { _, preset ->
                val locked = isLocked(preset)
                PresetCard(
                    name = preset.name,
                    thumbnail = presetThumbs[preset.id],
                    selected = preset.id == selectedPresetId,
                    onClick = { if (locked) onLockedSelect(preset) else onSelectPreset(preset) },
                    size = 66.dp,
                    locked = locked
                )
            }
        }
        NeonSlider(
            label = "Look strength",
            value = adjustments.intensity,
            range = 0f..1f,
            defaultValue = 1f,
            format = { "${(it * 100).roundToInt()}%" },
            onValueChange = { v -> onUpdate { it.copy(intensity = v) } }
        )
    }
}

/** Small selectable pill used for category filters. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text,
        color = if (selected) Color.White else Studio.TextSecondary,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .neonGlow(Studio.Violet, 8.dp, 12.dp, if (selected) 0.7f else 0f)
            .clip(shape)
            .background(if (selected) Studio.AccentBrush else Studio.GlassFill)
            .border(1.dp, Studio.GlassStroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
fun SmallPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Text(
        text,
        color = Studio.Cyan,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(shape)
            .background(Studio.Cyan.copy(alpha = 0.10f))
            .border(1.dp, Studio.Cyan.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun SliderSet(
    category: ToolCategory,
    a: AdjustmentParams,
    onUpdate: ((AdjustmentParams) -> AdjustmentParams) -> Unit
) {
    when (category) {
        ToolCategory.LIGHT -> {
            NeonSlider(
                "Exposure", a.exposure, -2f..2f, { v -> onUpdate { it.copy(exposure = v) } },
                defaultValue = 0f, track = Studio.ExposureTrack,
                format = { String.format("%+.2f EV", it) }
            )
            NeonSlider("Contrast", a.contrast, 0.5f..1.5f, { v -> onUpdate { it.copy(contrast = v) } }, defaultValue = 1f)
            NeonSlider("Highlights", a.highlights, -1f..1f, { v -> onUpdate { it.copy(highlights = v) } }, defaultValue = 0f)
            NeonSlider("Shadows", a.shadows, -1f..1f, { v -> onUpdate { it.copy(shadows = v) } }, defaultValue = 0f)
            NeonSlider("Clarity", a.clarity, -1f..1f, { v -> onUpdate { it.copy(clarity = v) } }, defaultValue = 0f)
            NeonSlider("Whites", a.whites, -1f..1f, { v -> onUpdate { it.copy(whites = v) } }, defaultValue = 0f)
            NeonSlider("Blacks", a.blacks, -1f..1f, { v -> onUpdate { it.copy(blacks = v) } }, defaultValue = 0f)
            NeonSlider("Dehaze", a.dehaze, -1f..1f, { v -> onUpdate { it.copy(dehaze = v) } }, defaultValue = 0f)
        }
        ToolCategory.COLOR -> {
            NeonSlider(
                "Saturation", a.saturation, 0f..2f, { v -> onUpdate { it.copy(saturation = v) } },
                defaultValue = 1f, track = Studio.SaturationTrack
            )
            NeonSlider("Vibrance", a.vibrance, -1f..1f, { v -> onUpdate { it.copy(vibrance = v) } }, defaultValue = 0f)
            NeonSlider(
                "Temperature", a.warmth, -1f..1f, { v -> onUpdate { it.copy(warmth = v) } },
                defaultValue = 0f, track = Studio.WarmthTrack
            )
            NeonSlider(
                "Tint", a.tint, -1f..1f, { v -> onUpdate { it.copy(tint = v) } },
                defaultValue = 0f, track = Studio.TintTrack
            )
            NeonSlider("Matte fade", a.fade, 0f..1f, { v -> onUpdate { it.copy(fade = v) } }, defaultValue = 0f)
            NeonSlider(
                "Shadow tone hue", a.splitShadowHue, 0f..360f, { v -> onUpdate { it.copy(splitShadowHue = v) } },
                defaultValue = 210f, track = Studio.HueTrack, format = { "${it.roundToInt()}°" }
            )
            NeonSlider("Shadow tone", a.splitShadowAmount, 0f..1f, { v -> onUpdate { it.copy(splitShadowAmount = v) } }, defaultValue = 0f)
            NeonSlider(
                "Highlight tone hue", a.splitHighlightHue, 0f..360f, { v -> onUpdate { it.copy(splitHighlightHue = v) } },
                defaultValue = 40f, track = Studio.HueTrack, format = { "${it.roundToInt()}°" }
            )
            NeonSlider("Highlight tone", a.splitHighlightAmount, 0f..1f, { v -> onUpdate { it.copy(splitHighlightAmount = v) } }, defaultValue = 0f)
        }
        ToolCategory.EFFECTS -> {
            NeonSlider("Bloom glow", a.bloom, 0f..1f, { v -> onUpdate { it.copy(bloom = v) } }, defaultValue = 0f)
            NeonSlider("Film halation", a.halation, 0f..1f, { v -> onUpdate { it.copy(halation = v) } }, defaultValue = 0f)
            NeonSlider("Light leak", a.lightLeak, 0f..1f, { v -> onUpdate { it.copy(lightLeak = v) } }, defaultValue = 0f)
            NeonSlider("Film grain", a.grain, 0f..1f, { v -> onUpdate { it.copy(grain = v) } }, defaultValue = 0f)
        }
        ToolCategory.LENS -> {
            NeonSlider("Vignette", a.vignette, -1f..1f, { v -> onUpdate { it.copy(vignette = v) } }, defaultValue = 0f)
            NeonSlider("Chromatic aberration", a.chromatic, 0f..1f, { v -> onUpdate { it.copy(chromatic = v) } }, defaultValue = 0f)
            NeonSlider("Sharpen", a.sharpen, 0f..1f, { v -> onUpdate { it.copy(sharpen = v) } }, defaultValue = 0f)
        }
        ToolCategory.LOOKS, ToolCategory.CROP -> Unit
    }
}


// =====================================================================================
//  Crop tool
// =====================================================================================

/** Aspect presets: 0 = free, -1 = the photo's own shape. */
private val cropAspects: List<Pair<String, Float>> = listOf(
    "Free" to 0f,
    "Original" to -1f,
    "1:1" to 1f,
    "4:5" to 4f / 5f,
    "2:3" to 2f / 3f,
    "3:2" to 3f / 2f,
    "16:9" to 16f / 9f,
    "9:16" to 9f / 16f
)

/** Largest centered crop of [aspect] (pixel width/height) inside a frame of [frameAspect]. */
fun centeredCrop(aspect: Float, frameAspect: Float): CropBox {
    if (aspect <= 0f) return CropBox()
    val n = aspect / frameAspect // normalized width / height
    return if (n >= 1f) {
        val h = 1f / n
        CropBox(0f, (1f - h) / 2f, 1f, (1f + h) / 2f)
    } else {
        CropBox((1f - n) / 2f, 0f, (1f + n) / 2f, 1f)
    }
}

@Composable
private fun CropControls(
    a: AdjustmentParams,
    onUpdate: ((AdjustmentParams) -> AdjustmentParams) -> Unit,
    frameAspect: Float
) {
    val selectedAspect = when {
        a.cropAspect <= 0f -> 0f
        kotlin.math.abs(a.cropAspect - frameAspect) < 0.001f -> -1f
        else -> a.cropAspect
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
        items(cropAspects, key = { it.first }) { (label, value) ->
            val isSelected = if (value == -1f) selectedAspect == -1f else kotlin.math.abs(selectedAspect - value) < 0.001f
            FilterPill(label, isSelected) {
                val ratio = if (value == -1f) frameAspect else value
                val box = if (ratio > 0f) centeredCrop(ratio, frameAspect) else CropBox(a.cropLeft, a.cropTop, a.cropRight, a.cropBottom)
                onUpdate {
                    it.copy(cropAspect = ratio, cropLeft = box.left, cropTop = box.top, cropRight = box.right, cropBottom = box.bottom)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconOrb(Icons.Rounded.RotateRight, "Rotate 90°", {
            onUpdate {
                // the frame turns, so re-center the crop with the same ratio
                val box = centeredCrop(it.cropAspect, 1f / frameAspect)
                it.copy(rotation = (it.rotation + 1) % 4, cropLeft = box.left, cropTop = box.top, cropRight = box.right, cropBottom = box.bottom)
            }
        }, size = 42.dp)
        IconOrb(Icons.Rounded.Flip, "Flip horizontal", { onUpdate { it.copy(flipH = !it.flipH) } }, active = a.flipH, size = 42.dp)
        IconOrb(Icons.Rounded.SwapVert, "Flip vertical", { onUpdate { it.copy(flipV = !it.flipV) } }, active = a.flipV, size = 42.dp)
        IconOrb(Icons.Rounded.CropFree, "Reset crop", {
            onUpdate {
                it.copy(
                    flipH = false, flipV = false, rotation = 0, straighten = 0f,
                    cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f, cropAspect = 0f
                )
            }
        }, enabled = a.hasGeometry, size = 42.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            "${((a.cropRight - a.cropLeft) * 100).roundToInt()}% × ${((a.cropBottom - a.cropTop) * 100).roundToInt()}%",
            color = Studio.TextMuted,
            fontSize = 11.sp
        )
    }
    Spacer(Modifier.height(10.dp))
    NeonSlider(
        "Straighten", a.straighten, -45f..45f, { v -> onUpdate { it.copy(straighten = v) } },
        defaultValue = 0f, format = { String.format("%+.1f°", it) }
    )
}

// =====================================================================================
//  Undo / redo
// =====================================================================================

/**
 * Undo/redo history. Rapid changes (a slider drag) within [mergeWindowMs] become one step.
 * [canUndo] / [canRedo] are Compose state, so buttons update by themselves.
 */
class EditHistory<T>(private val limit: Int = 80, private val mergeWindowMs: Long = 700L) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var lastRecordAt = 0L

    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    /** Call with the state *before* a change. */
    fun record(before: T, merge: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!merge || now - lastRecordAt > mergeWindowMs || undoStack.isEmpty()) {
            undoStack.addLast(before)
            if (undoStack.size > limit) undoStack.removeFirst()
        }
        lastRecordAt = now
        redoStack.clear()
        sync()
    }

    fun undo(current: T): T? {
        val previous = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        lastRecordAt = 0L
        sync()
        return previous
    }

    fun redo(current: T): T? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        lastRecordAt = 0L
        sync()
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        sync()
    }

    private fun sync() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }
}
