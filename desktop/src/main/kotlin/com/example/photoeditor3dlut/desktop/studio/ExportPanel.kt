package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================================
//  Export options
// =====================================================================================

enum class ExportFormat(val label: String, val extension: String) {
    JPEG("JPEG", "jpg"),
    PNG("PNG", "png")
}

enum class ExportSize(val label: String, val maxDimension: Int?) {
    ORIGINAL("Original", null),
    UHD("4K", 3840),
    QHD("2K", 2560),
    FHD("1080p", 1920)
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.JPEG,
    val quality: Int = 95,
    val size: ExportSize = ExportSize.ORIGINAL,
    /** File name (single) or name prefix (batch), without extension. */
    val name: String = ""
)

private val illegalFileChars = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

/** Drops characters that are not allowed in file names (used while typing). */
fun cleanFileNameInput(name: String): String = name.replace(illegalFileChars, "").take(120)

/** Final file name: illegal characters removed, trimmed, never empty. */
fun sanitizeFileName(name: String, fallback: String): String =
    cleanFileNameInput(name).trim().trim('.').ifBlank { fallback }

// =====================================================================================
//  Export screen
// =====================================================================================

/**
 * Full-screen export panel in the studio style. The platform supplies the destination picker
 * (folder browser on desktop, album picker on Android).
 */
@Composable
fun ExportPanel(
    title: String,
    subtitle: String,
    options: ExportOptions,
    onOptionsChange: (ExportOptions) -> Unit,
    nameLabel: String,
    namePlaceholder: String,
    destinationLabel: String,
    onExport: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    preview: ImageBitmap? = null,
    exporting: Boolean = false,
    exportEnabled: Boolean = true,
    exportText: String = "Export",
    destination: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize()) {
        // ---------------------------------------------------------------- Header
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconOrb(Icons.AutoMirrored.Rounded.ArrowBack, "Close export", onClose)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GradientTitle(title)
                Text(subtitle, color = Studio.TextSecondary, fontSize = 12.sp, maxLines = 1)
            }
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .neonGlow(Studio.Violet, 10.dp, 14.dp, 0.7f)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                SectionLabel(destinationLabel)
                Spacer(Modifier.height(10.dp))
                destination()
            }

            GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                SectionLabel(nameLabel)
                Spacer(Modifier.height(10.dp))
                StudioTextField(
                    value = options.name,
                    onValueChange = { onOptionsChange(options.copy(name = cleanFileNameInput(it))) },
                    placeholder = namePlaceholder,
                    suffix = "." + options.format.extension
                )
            }

            GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                SectionLabel("Format")
                Spacer(Modifier.height(10.dp))
                SegmentedTabs(
                    items = ExportFormat.entries.map { TabItem(it.label) },
                    selectedIndex = options.format.ordinal,
                    onSelect = { onOptionsChange(options.copy(format = ExportFormat.entries[it])) },
                    height = 42.dp
                )
                if (options.format == ExportFormat.JPEG) {
                    Spacer(Modifier.height(10.dp))
                    NeonSlider(
                        label = "Quality",
                        value = options.quality.toFloat(),
                        range = 60f..100f,
                        defaultValue = 95f,
                        format = { "${it.toInt()}" },
                        onValueChange = { onOptionsChange(options.copy(quality = it.toInt())) }
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Lossless, larger files", color = Studio.TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                SectionLabel("Size")
                Spacer(Modifier.height(10.dp))
                SegmentedTabs(
                    items = ExportSize.entries.map { TabItem(it.label) },
                    selectedIndex = options.size.ordinal,
                    onSelect = { onOptionsChange(options.copy(size = ExportSize.entries[it])) },
                    height = 42.dp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    options.size.maxDimension?.let { "Longest side up to $it px" } ?: "Full resolution of each photo",
                    color = Studio.TextMuted,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(12.dp))
        GlowButton(
            text = exportText,
            icon = Icons.Rounded.IosShare,
            enabled = exportEnabled,
            loading = exporting,
            onClick = onExport,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
    }
}

/** Glass text field used by the export and explorer screens. */
@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    suffix: String? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.25f))
            .border(1.dp, Studio.GlassStroke, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = Studio.TextMuted, fontSize = 14.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Studio.TextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(Studio.Cyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (suffix != null) {
            Text(suffix, color = Studio.Cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
