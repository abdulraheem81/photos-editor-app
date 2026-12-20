package com.example.photoeditor3dlut.desktop.studio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =====================================================================================
//  Model
// =====================================================================================

/** One image known to the explorer. [key] is a Uri string on Android, an absolute path on desktop. */
data class ExplorerImage(
    val key: String,
    val name: String,
    val folderKey: String,
    val folderName: String,
    val dateMillis: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    /** Folder path (Android: MediaStore RELATIVE_PATH like "Pictures/Trips/", desktop: absolute path). */
    val folderPath: String = ""
)

data class ExplorerFolder(
    val key: String,
    val name: String,
    val count: Int,
    val cover: ExplorerImage?
)

enum class ExplorerSort(val label: String) { NEWEST("Newest"), OLDEST("Oldest"), NAME("Name"), SIZE("Size") }

fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

private sealed interface GridEntry {
    data class Header(val title: String, val count: Int) : GridEntry
    data class Tile(val image: ExplorerImage) : GridEntry
}

// =====================================================================================
//  Explorer
// =====================================================================================

/**
 * Built-in photo explorer: folder chips, search, sort, two grid densities, month sections
 * and (optionally) multi-select. Platform code supplies the images and a thumbnail loader.
 */
@Composable
fun ImageExplorer(
    images: List<ExplorerImage>,
    loading: Boolean,
    multiSelect: Boolean,
    loadThumbnail: suspend (ExplorerImage, Int) -> ImageBitmap?,
    onOpen: (List<ExplorerImage>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = if (multiSelect) "Select photos" else "Open a photo",
    maxSelection: Int = 50,
    actions: @Composable RowScope.() -> Unit = {},
    emptyContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var folderKey by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(ExplorerSort.NEWEST) }
    var large by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    val folders = remember(images) {
        images.groupBy { it.folderKey }
            .map { (key, list) ->
                ExplorerFolder(key, list.first().folderName, list.size, list.maxByOrNull { it.dateMillis })
            }
            .sortedByDescending { it.count }
    }
    LaunchedEffect(folders) {
        if (folderKey != null && folders.none { it.key == folderKey }) folderKey = null
    }

    val filtered = remember(images, query, folderKey, sort) {
        val q = query.trim()
        images.asSequence()
            .filter { folderKey == null || it.folderKey == folderKey }
            .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.folderName.contains(q, ignoreCase = true) }
            .let { seq ->
                when (sort) {
                    ExplorerSort.NEWEST -> seq.sortedByDescending { it.dateMillis }
                    ExplorerSort.OLDEST -> seq.sortedBy { it.dateMillis }
                    ExplorerSort.NAME -> seq.sortedBy { it.name.lowercase() }
                    ExplorerSort.SIZE -> seq.sortedByDescending { it.sizeBytes }
                }
            }
            .toList()
    }

    val entries = remember(filtered, sort) {
        if (sort == ExplorerSort.NEWEST || sort == ExplorerSort.OLDEST) {
            val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            val out = ArrayList<GridEntry>(filtered.size + 24)
            var current: String? = null
            var headerIndex = -1
            var count = 0
            for (img in filtered) {
                val label = if (img.dateMillis > 0) fmt.format(Date(img.dateMillis)) else "Unknown date"
                if (label != current) {
                    if (headerIndex >= 0) out[headerIndex] = GridEntry.Header(current!!, count)
                    current = label
                    count = 0
                    headerIndex = out.size
                    out.add(GridEntry.Header(label, 0))
                }
                count++
                out.add(GridEntry.Tile(img))
            }
            if (headerIndex >= 0) out[headerIndex] = GridEntry.Header(current!!, count)
            out
        } else {
            filtered.map { GridEntry.Tile(it) }
        }
    }

    val byKey = remember(images) { images.associateBy { it.key } }
    val gridState = rememberLazyGridState()
    LaunchedEffect(folderKey, sort, query) { if (entries.isNotEmpty()) gridState.scrollToItem(0) }
    val thumbPx = if (large) 420 else 260

    Column(modifier.fillMaxSize()) {
        // ---------------------------------------------------------------- Header
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconOrb(Icons.AutoMirrored.Rounded.ArrowBack, "Close explorer", onClose)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                GradientTitle(title)
                Text(
                    if (loading && images.isEmpty()) "Scanning your photos…"
                    else "${images.size} photos · ${folders.size} folders",
                    color = Studio.TextSecondary,
                    fontSize = 12.sp
                )
            }
            actions()
        }
        Spacer(Modifier.height(14.dp))

        // ---------------------------------------------------------------- Search
        SearchField(query, { query = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))

        // ---------------------------------------------------------------- Folders
        if (folders.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                item(key = "__all") {
                    FolderChip(
                        name = "All photos",
                        count = images.size,
                        cover = images.maxByOrNull { it.dateMillis },
                        selected = folderKey == null,
                        loadThumbnail = loadThumbnail,
                        onClick = { folderKey = null }
                    )
                }
                items(folders, key = { it.key }) { folder ->
                    FolderChip(
                        name = folder.name,
                        count = folder.count,
                        cover = folder.cover,
                        selected = folderKey == folder.key,
                        loadThumbnail = loadThumbnail,
                        onClick = { folderKey = folder.key }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // ---------------------------------------------------------------- Sort / density
        Row(verticalAlignment = Alignment.CenterVertically) {
            SegmentedTabs(
                items = ExplorerSort.entries.map { TabItem(it.label) },
                selectedIndex = sort.ordinal,
                onSelect = { sort = ExplorerSort.entries[it] },
                modifier = Modifier.weight(1f),
                height = 40.dp
            )
            Spacer(Modifier.width(10.dp))
            IconOrb(
                if (large) Icons.Rounded.ViewModule else Icons.Rounded.GridView,
                if (large) "Smaller tiles" else "Larger tiles",
                { large = !large },
                size = 40.dp
            )
        }
        Spacer(Modifier.height(12.dp))

        // ---------------------------------------------------------------- Grid
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && images.isEmpty() -> LoadingGrid(large)
                images.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (emptyContent != null) emptyContent() else {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = Studio.TextMuted, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No photos found", color = Studio.TextSecondary, fontSize = 15.sp)
                    }
                }
                filtered.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Studio.TextMuted, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Nothing matches “${query.trim()}”", color = Studio.TextSecondary, fontSize = 14.sp)
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (large) 168.dp else 104.dp),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 96.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        count = entries.size,
                        key = { i ->
                            when (val e = entries[i]) {
                                is GridEntry.Header -> "h:" + e.title
                                is GridEntry.Tile -> e.image.key
                            }
                        },
                        span = { i -> if (entries[i] is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) }
                    ) { i ->
                        when (val e = entries[i]) {
                            is GridEntry.Header -> MonthHeader(e.title, e.count)
                            is GridEntry.Tile -> {
                                val img = e.image
                                val index = selected.indexOf(img.key)
                                ExplorerTile(
                                    image = img,
                                    large = large,
                                    thumbPx = thumbPx,
                                    multiSelect = multiSelect,
                                    selectionIndex = index,
                                    loadThumbnail = loadThumbnail,
                                    onClick = {
                                        when {
                                            !multiSelect -> onOpen(listOf(img))
                                            index >= 0 -> selected.remove(img.key)
                                            selected.size < maxSelection -> selected.add(img.key)
                                            else -> Unit
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ------------------------------------------------------------ Selection bar
            // Fully qualified: inside Column, the ColumnScope overload would be picked otherwise.
            androidx.compose.animation.AnimatedVisibility(
                visible = multiSelect && selected.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .neonGlow(Studio.Violet, 18.dp, 24.dp, 0.8f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xF0101020))
                        .border(1.dp, Studio.GlassStroke, RoundedCornerShape(24.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconOrb(Icons.Rounded.Close, "Clear selection", { selected.clear() }, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${selected.size} selected", color = Studio.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            if (selected.size >= maxSelection) "Maximum $maxSelection" else "Tap photos to add more",
                            color = Studio.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    GlowButton(
                        text = "Open ${selected.size}",
                        icon = Icons.Rounded.Check,
                        onClick = { onOpen(selected.mapNotNull { byKey[it] }) }
                    )
                }
            }
        }
    }
}

// =====================================================================================
//  Pieces
// =====================================================================================

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .height(48.dp)
            .glass(shape, sheen = false)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Studio.TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text("Search photos and folders", color = Studio.TextMuted, fontSize = 14.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Studio.TextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(Studio.Cyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close,
                "Clear search",
                tint = Studio.TextSecondary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onChange("") }
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun FolderChip(
    name: String,
    count: Int,
    cover: ExplorerImage?,
    selected: Boolean,
    loadThumbnail: suspend (ExplorerImage, Int) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .neonGlow(Studio.Violet, 12.dp, 18.dp, if (selected) 0.9f else 0f)
            .clip(shape)
            .background(if (selected) Brush.linearGradient(listOf(Studio.Violet.copy(alpha = 0.45f), Studio.Cyan.copy(alpha = 0.25f))) else Studio.GlassFill)
            .border(1.dp, if (selected) Brush.linearGradient(listOf(Studio.Violet, Studio.Cyan)) else Studio.GlassStroke, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1A1A2B))
        ) {
            if (cover != null) Thumb(cover, 120, loadThumbnail, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                name,
                color = Studio.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(110.dp)
            )
            Text("$count", color = if (selected) Studio.Cyan else Studio.TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MonthHeader(title: String, count: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp, start = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Studio.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Text("$count", color = Studio.TextMuted, fontSize = 12.sp)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Studio.Violet.copy(alpha = 0.5f), Color.Transparent)))
        )
    }
}

@Composable
private fun ExplorerTile(
    image: ExplorerImage,
    large: Boolean,
    thumbPx: Int,
    multiSelect: Boolean,
    selectionIndex: Int,
    loadThumbnail: suspend (ExplorerImage, Int) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val isSelected = selectionIndex >= 0
    val scale by animateFloatAsState(if (isSelected) 0.92f else 1f, spring(dampingRatio = 0.6f), label = "tileScale")
    val shape = RoundedCornerShape(if (large) 20.dp else 14.dp)
    Box(
        Modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .neonGlow(Studio.Violet, 10.dp, if (large) 20.dp else 14.dp, if (isSelected) 1f else 0f)
            .clip(shape)
            .background(Color(0xFF14141F))
            .border(
                if (isSelected) 2.5.dp else 1.dp,
                if (isSelected) Brush.linearGradient(listOf(Studio.Violet, Studio.Cyan)) else SolidColor(Color.White.copy(alpha = 0.08f)),
                shape
            )
            .clickable(onClick = onClick)
    ) {
        Thumb(image, thumbPx, loadThumbnail, Modifier.fillMaxSize())
        if (large) {
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .padding(start = 10.dp, end = 10.dp, top = 18.dp, bottom = 8.dp)
            ) {
                Text(image.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val info = listOfNotNull(
                    if (image.width > 0 && image.height > 0) "${image.width}×${image.height}" else null,
                    formatBytes(image.sizeBytes).ifEmpty { null }
                ).joinToString(" · ")
                if (info.isNotEmpty()) Text(info, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 1)
            }
        }
        if (multiSelect) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Studio.AccentBrush else SolidColor(Color.Black.copy(alpha = 0.35f)))
                    .border(1.5.dp, Color.White.copy(alpha = if (isSelected) 0.9f else 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Text("${selectionIndex + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Async thumbnail with a soft fade-in. */
@Composable
private fun Thumb(
    image: ExplorerImage,
    sizePx: Int,
    loadThumbnail: suspend (ExplorerImage, Int) -> ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, image.key, sizePx) {
        value = runCatching { loadThumbnail(image, sizePx) }.getOrNull()
    }
    val alpha by animateFloatAsState(if (bitmap != null) 1f else 0f, tween(320), label = "thumbFade")
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = image.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.graphicsLayer { this.alpha = alpha }
        )
    }
}

@Composable
private fun LoadingGrid(large: Boolean) {
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0.04f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "shimmerAlpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (large) 168.dp else 104.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize()
    ) {
        items(count = 24) {
            Box(
                Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = t))
            )
        }
    }
}
