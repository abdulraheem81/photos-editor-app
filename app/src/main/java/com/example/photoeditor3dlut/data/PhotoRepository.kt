package com.example.photoeditor3dlut.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.photoeditor3dlut.filter.AdjustmentParams
import com.example.photoeditor3dlut.filter.Lut3D
import com.example.photoeditor3dlut.filter.Lut3DProcessor
import com.example.photoeditor3dlut.ui.studio.ExportFormat
import com.example.photoeditor3dlut.ui.studio.ExportOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.max

data class BulkResult(
    val uri: Uri,
    val savedUri: Uri?,
    val error: String? = null
)

class PhotoRepository(private val context: Context) {

    companion object {
        /** Default album for exports: Pictures/PhotoEditor3DLut */
        val DEFAULT_ALBUM = "${Environment.DIRECTORY_PICTURES}/PhotoEditor3DLut"
    }

    suspend fun loadBitmap(uri: Uri, maxDimension: Int? = null): Bitmap = withContext(Dispatchers.IO) {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("Unable to open image stream")
        }

        val argb = if (raw.config != Bitmap.Config.ARGB_8888) {
            raw.copy(Bitmap.Config.ARGB_8888, true).also { raw.recycle() }
        } else {
            raw
        }

        if (maxDimension != null) {
            Lut3DProcessor.createThumbnail(argb, maxDimension)
        } else {
            argb
        }
    }

    /** Display name of a picked photo, without extension (used for batch file names). */
    fun displayNameOf(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
        }
    }.getOrNull()

    /**
     * Saves into the media library.
     * @param album MediaStore relative path such as "Pictures/PhotoEditor3DLut" or "DCIM/Camera".
     */
    suspend fun saveBitmap(
        bitmap: Bitmap,
        displayName: String,
        album: String = DEFAULT_ALBUM,
        format: ExportFormat = ExportFormat.JPEG,
        quality: Int = 95
    ): Uri = withContext(Dispatchers.IO) {
        val mime = if (format == ExportFormat.PNG) "image/png" else "image/jpeg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.${format.extension}")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, album.trim('/'))
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Failed to create MediaStore entry")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                val compress = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                if (!bitmap.compress(compress, quality.coerceIn(1, 100), out)) {
                    error("Failed to encode ${format.label}")
                }
            } ?: error("Failed to open output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    /** Loads [uri] in full resolution, downsizes to the export size and applies the look. */
    suspend fun renderForExport(
        uri: Uri,
        lut: Lut3D,
        adjustments: AdjustmentParams,
        options: ExportOptions
    ): Bitmap {
        val full = loadBitmap(uri)
        val maxDim = options.size.maxDimension
        // Pre-shrink only when even the crop would stay above the target size,
        // so the final longest side matches the chosen export size after cropping.
        val cropShare = if (adjustments.hasGeometry) {
            max(adjustments.cropRight - adjustments.cropLeft, adjustments.cropBottom - adjustments.cropTop).coerceIn(0.05f, 1f)
        } else 1f
        val preMax = maxDim?.let { (it / cropShare).toInt() }
        val sized = if (preMax != null && max(full.width, full.height) > preMax) {
            Lut3DProcessor.createThumbnail(full, preMax).also { if (it !== full) full.recycle() }
        } else full
        val edited = withContext(Dispatchers.Default) { Lut3DProcessor.apply(sized, lut, adjustments) }
        if (edited !== sized) sized.recycle()
        if (maxDim != null && max(edited.width, edited.height) > maxDim) {
            val fitted = Lut3DProcessor.createThumbnail(edited, maxDim)
            if (fitted !== edited) edited.recycle()
            return fitted
        }
        return edited
    }

    /**
     * Processes many photos in parallel (bounded to 3 concurrent decodes/exports to avoid OOM).
     */
    suspend fun processBulk(
        uris: List<Uri>,
        lut: Lut3D,
        adjustments: AdjustmentParams,
        options: ExportOptions = ExportOptions(),
        album: String = "$DEFAULT_ALBUM/Batch",
        onItemCompleted: (completedCount: Int, total: Int) -> Unit
    ): List<BulkResult> = coroutineScope {
        val semaphore = Semaphore(3)
        var completed = 0
        val lock = Any()
        val timestamp = System.currentTimeMillis()

        uris.mapIndexed { index, uri ->
            async(Dispatchers.Default) {
                semaphore.withPermit {
                    val result = try {
                        val edited = renderForExport(uri, lut, adjustments, options)
                        val original = displayNameOf(uri) ?: "photo_${timestamp}_${index + 1}"
                        val savedUri = saveBitmap(
                            bitmap = edited,
                            displayName = options.name + original,
                            album = album,
                            format = options.format,
                            quality = options.quality
                        )
                        edited.recycle()
                        BulkResult(uri = uri, savedUri = savedUri)
                    } catch (t: Throwable) {
                        BulkResult(uri = uri, savedUri = null, error = t.message ?: "Unknown error")
                    }

                    val count = synchronized(lock) {
                        completed += 1
                        completed
                    }
                    onItemCompleted(count, uris.size)
                    result
                }
            }
        }.awaitAll()
    }
}
