package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private val imageExtensions = setOf("jpg", "jpeg", "png", "bmp", "gif")

/**
 * In-app folder browser for choosing an export destination:
 * quick places, clickable breadcrumb path, sub-folder list and "new folder".
 */
@Composable
fun FolderBrowser(
    current: File,
    onNavigate: (File) -> Unit,
    places: List<Pair<String, File>>,
    modifier: Modifier = Modifier
) {
    var refreshTick by remember { mutableIntStateOf(0) }
    var newFolder by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val folders = remember(current, refreshTick) {
        current.listFiles()
            ?.filter { it.isDirectory && !it.isHidden && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }
    val imageCount = remember(current, refreshTick) {
        current.listFiles()?.count { it.isFile && it.extension.lowercase() in imageExtensions } ?: 0
    }
    val crumbs = remember(current) {
        generateSequence(current) { it.parentFile }.toList().reversed()
    }

    Column(modifier.fillMaxWidth()) {
        // Quick places
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(places, key = { it.second.absolutePath }) { (label, dir) ->
                val selected = current.absolutePath == dir.absolutePath
                val shape = RoundedCornerShape(14.dp)
                Text(
                    label,
                    color = if (selected) Color.White else Studio.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier
                        .neonGlow(Studio.Violet, 10.dp, 14.dp, if (selected) 0.8f else 0f)
                        .clip(shape)
                        .background(if (selected) Studio.AccentBrush else Studio.GlassFill)
                        .border(1.dp, Studio.GlassStroke, shape)
                        .clickable { onNavigate(dir) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        // Breadcrumb
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            crumbs.forEachIndexed { i, dir ->
                val last = i == crumbs.lastIndex
                Text(
                    dir.name.ifBlank { dir.absolutePath },
                    color = if (last) Studio.Cyan else Studio.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigate(dir) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                if (!last) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        null,
                        tint = Studio.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // Folder list
        val listShape = RoundedCornerShape(16.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(listShape)
                .background(Color.Black.copy(alpha = 0.25f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), listShape)
        ) {
            LazyColumn(Modifier.fillMaxSize()) {
                current.parentFile?.let { parent ->
                    item(key = "__up") {
                        FolderRow(Icons.Rounded.ArrowUpward, "Up one level", null) { onNavigate(parent) }
                    }
                }
                items(folders, key = { it.absolutePath }) { dir ->
                    FolderRow(Icons.Rounded.Folder, dir.name, Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onNavigate(dir) }
                }
                if (folders.isEmpty()) {
                    item(key = "__empty") {
                        Text(
                            "No sub-folders",
                            color = Studio.TextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // New folder
        Row(verticalAlignment = Alignment.CenterVertically) {
            StudioTextField(
                value = newFolder,
                onValueChange = {
                    newFolder = cleanFileNameInput(it)
                    error = null
                },
                placeholder = "New folder name",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            SmallPill("Create folder", {
                val name = sanitizeFileName(newFolder, "")
                if (name.isNotEmpty()) {
                    val dir = File(current, name)
                    if (dir.exists() || dir.mkdirs()) {
                        newFolder = ""
                        refreshTick++
                        onNavigate(dir)
                    } else {
                        error = "Couldn't create folder here"
                    }
                }
            })
        }
        Spacer(Modifier.height(8.dp))
        Text(
            error ?: ("Saves to ${current.absolutePath}" + (if (imageCount > 0) "  ·  $imageCount images here" else "")),
            color = if (error != null) Studio.Pink else Studio.TextMuted,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FolderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    trailing: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Studio.Violet, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            name,
            color = Studio.TextPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) Icon(trailing, null, tint = Studio.TextMuted, modifier = Modifier.size(18.dp))
    }
}
