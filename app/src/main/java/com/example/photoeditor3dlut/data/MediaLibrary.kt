package com.example.photoeditor3dlut.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.photoeditor3dlut.ui.studio.ExplorerImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Reads the device photo library through MediaStore for the built-in explorer.
 */
class MediaLibrary(private val context: Context) {

    /** Thumbnail cache sized in kilobytes (1/8 of the app heap). */
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val decodeGate = Semaphore(4)

    /** Runtime permissions needed to browse the library on this Android version. */
    val requiredPermissions: Array<String>
        get() = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    /** True when at least some photos can be read (Android 14 "selected photos" counts). */
    fun hasAccess(): Boolean = requiredPermissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** True on Android 14+ when the user only shared a selection of photos. */
    fun isPartialAccess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED

    private val collection: Uri
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

    suspend fun queryImages(): List<ExplorerImage> = withContext(Dispatchers.IO) {
        val baseProjection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_ID,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            baseProjection + MediaStore.Images.Media.RELATIVE_PATH
        } else baseProjection
        val out = ArrayList<ExplorerImage>()
        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val bucketIdCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else -1
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                val taken = if (c.isNull(takenCol)) 0L else c.getLong(takenCol)
                val added = if (c.isNull(addedCol)) 0L else c.getLong(addedCol) * 1000L
                val bucket = if (c.isNull(bucketIdCol)) "unknown" else c.getString(bucketIdCol)
                out.add(
                    ExplorerImage(
                        key = uri.toString(),
                        name = c.getString(nameCol) ?: "Photo $id",
                        folderKey = bucket,
                        folderName = c.getString(bucketNameCol) ?: "Other",
                        dateMillis = if (taken > 0) taken else added,
                        sizeBytes = if (c.isNull(sizeCol)) 0L else c.getLong(sizeCol),
                        width = if (c.isNull(widthCol)) 0 else c.getInt(widthCol),
                        height = if (c.isNull(heightCol)) 0 else c.getInt(heightCol),
                        folderPath = if (pathCol >= 0 && !c.isNull(pathCol)) c.getString(pathCol) else ""
                    )
                )
            }
        }
        out
    }

    suspend fun thumbnail(image: ExplorerImage, sizePx: Int): ImageBitmap? {
        val cacheKey = "${image.key}@$sizePx"
        cache.get(cacheKey)?.let { return it.asImageBitmap() }
        return decodeGate.withPermit {
            withContext(Dispatchers.IO) {
                cache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }
                val uri = Uri.parse(image.key)
                val bmp = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
                    } else {
                        decodeSampled(uri, sizePx)
                    }
                }.getOrNull() ?: return@withContext null
                cache.put(cacheKey, bmp)
                bmp.asImageBitmap()
            }
        }
    }

    private fun decodeSampled(uri: Uri, sizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val minSide = minOf(bounds.outWidth, bounds.outHeight)
        while (minSide / (sample * 2) >= sizePx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
