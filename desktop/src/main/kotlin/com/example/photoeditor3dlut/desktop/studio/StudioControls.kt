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
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.photoeditor3dlut.desktop.AdjustmentParams
import com.example.photoeditor3dlut.desktop.Lut3D
import kotlin.math.roundToInt

val ToolTabs: List<TabItem> = listOf(
    TabItem(ToolCategory.LOOKS.label, Icons.Rounded.AutoAwesome),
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
    onImportCube: (() -> Unit)? = null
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
                ToolCategory.LOOKS -> LooksControls(presets, selectedPresetId, presetThumbs, onSelectPreset, adjustments, onUpdate, onImportCube)
                else -> Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SliderSet(cat, adjustments, onUpdate)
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
    onImportCube: (() -> Unit)?
) {
    val listState = rememberLazyListState()
    val selectedIndex = presets.indexOfFirst { it.id == selectedPresetId }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }
    Column(Modifier.fillMaxWidth()) {
        SectionLabel(
            "3D LUT looks · ${presets.size}",
            trailing = if (onImportCube != null) {
                { SmallPill("+ Import .cube", onImportCube) }
            } else null
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
        ) {
            itemsIndexed(presets, key = { _, p -> p.id }) { _, preset ->
                PresetCard(
                    name = preset.name,
                    thumbnail = presetThumbs[preset.id],
                    selected = preset.id == selectedPresetId,
                    onClick = { onSelectPreset(preset) },
                    size = 66.dp
                )
            }
        }
        Spacer(Modifier.height(4.dp))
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
        }
        ToolCategory.LOOKS -> Unit
    }
}
