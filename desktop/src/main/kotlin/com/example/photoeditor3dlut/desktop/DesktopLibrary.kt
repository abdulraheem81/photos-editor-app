package com.example.photoeditor3dlut.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.example.photoeditor3dlut.desktop.studio.ExplorerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import javax.imageio.ImageIO
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min

/**
 * Scans photo folders on disk for the built-in explorer and produces fast,
 * subsampled thumbnails.
 */
class DesktopLibrary {

    private val extensions = setOf("jpg", "jpeg", "png", "bmp", "gif", "wbmp")
    private val skipDirs = setOf(
        "node_modules", "library", "appdata", "application data", "\$recycle.bin",
        "system volume information", "build", "target", ".gradle", ".git"
    )
    private val decodeGate = Semaphore(4)
    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean = size > 600
    }

    /** Pictures, Desktop, Downloads and Documents of the current user (those that exist). */
    fun defaultRoots(): List<File> {
        val home = File(System.getProperty("user.home"))
        return listOf("Pictures", "Desktop", "Downloads", "Documents")
            .map { File(home, it) }
            .filter { it.isDirectory }
            .ifEmpty { listOf(home) }
    }

    fun isImage(file: File): Boolean = file.isFile && file.extension.lowercase() in extensions

    suspend fun scan(roots: List<File>, maxDepth: Int = 6, maxFiles: Int = 12_000): List<ExplorerImage> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<ExplorerImage>()
            val seen = HashSet<String>()
            suspend fun walk(dir: File, depth: Int) {
                if (out.size >= maxFiles || depth > maxDepth) return
                coroutineContext.ensureActive()
                val children = dir.listFiles() ?: return
                for (f in children) {
                    if (out.size >= maxFiles) return
                    if (f.isHidden || f.name.startsWith(".")) continue
                    if (f.isDirectory) {
                        if (f.name.lowercase() !in skipDirs) walk(f, depth + 1)
                    } else if (f.extension.lowercase() in extensions) {
                        val path = f.absolutePath
                        if (!seen.add(path)) continue
                        val parent = f.parentFile
                        out.add(
                            ExplorerImage(
                                key = path,
                                name = f.name,
                                folderKey = parent?.absolutePath ?: "",
                                folderName = parent?.let { p -> p.name.ifBlank { p.absolutePath } } ?: "Files",
                                dateMillis = f.lastModified(),
                                sizeBytes = f.length()
                            )
                        )
                    }
                }
            }
            for (root in roots) walk(root, 0)
            out
        }

    suspend fun thumbnail(image: ExplorerImage, sizePx: Int): ImageBitmap? {
        val cacheKey = "${image.key}@$sizePx"
        synchronized(cache) { cache[cacheKey] }?.let { return it }
        return decodeGate.withPermit {
            withContext(Dispatchers.IO) {
                synchronized(cache) { cache[cacheKey] }?.let { return@withContext it }
                val bmp = runCatching { readSubsampled(File(image.key), sizePx) }.getOrNull()
                    ?.toComposeImageBitmap() ?: return@withContext null
                synchronized(cache) { cache[cacheKey] = bmp }
                bmp
            }
        }
    }

    /** Decodes only every n-th pixel so large photos load in milliseconds. */
    private fun readSubsampled(file: File, sizePx: Int): java.awt.image.BufferedImage? {
        ImageIO.createImageInputStream(file)?.use { iis ->
            val readers = ImageIO.getImageReaders(iis)
            if (!readers.hasNext()) return null
            val reader = readers.next()
            try {
                reader.setInput(iis, true, true)
                val w = reader.getWidth(0)
                val h = reader.getHeight(0)
                val step = max(1, min(w, h) / sizePx)
                val param = reader.defaultReadParam
                param.setSourceSubsampling(step, step, 0, 0)
                val img = reader.read(0, param) ?: return null
                val shortSide = min(img.width, img.height).coerceAtLeast(1)
                val target = (sizePx.toLong() * max(img.width, img.height) / shortSide).toInt()
                return DesktopLut3DProcessor.scaleForPreview(img, maxDimension = target.coerceAtLeast(sizePx))
            } finally {
                reader.dispose()
            }
        }
        return null
    }
}
