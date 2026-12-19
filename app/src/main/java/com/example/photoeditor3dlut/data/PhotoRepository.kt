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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class BulkResult(
    val uri: Uri,
    val savedUri: Uri?,
    val error: String? = null
)

class PhotoRepository(private val context: Context) {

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

    suspend fun saveBitmap(
        bitmap: Bitmap,
        displayName: String,
        subFolder: String = "PhotoEditor3DLut"
    ): Uri = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$subFolder")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Failed to create MediaStore entry")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                    error("Failed to compress JPEG")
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

    /**
     * Processes many photos in parallel (bounded to 3 concurrent decodes/exports to avoid OOM).
     */
    suspend fun processBulk(
        uris: List<Uri>,
        lut: Lut3D,
        adjustments: AdjustmentParams,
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
                        val src = loadBitmap(uri)
                        val edited = Lut3DProcessor.apply(src, lut, adjustments)
                        if (edited !== src) src.recycle()
                        val savedUri = saveBitmap(
                            bitmap = edited,
                            displayName = "batch_${timestamp}_${index + 1}",
                            subFolder = "PhotoEditor3DLut/Batch"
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
