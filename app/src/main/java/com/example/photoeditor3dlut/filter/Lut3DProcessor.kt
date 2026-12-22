package com.example.photoeditor3dlut.filter

import android.graphics.Bitmap
import kotlin.math.max

/**
 * Android bridge to the platform independent [ImageEngine].
 */
object Lut3DProcessor {

    /**
     * Color pipeline + geometry (flip, rotate, straighten and — unless [includeCrop] is false — crop).
     */
    fun apply(
        source: Bitmap,
        lut: Lut3D,
        adjustments: AdjustmentParams = AdjustmentParams(),
        includeCrop: Boolean = true,
        shouldContinue: () -> Boolean = { true }
    ): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val out = ImageEngine.process(pixels, width, height, lut, adjustments, shouldContinue)
        if (!adjustments.hasGeometry) return fromPixels(out, width, height)
        val frame = ImageEngine.applyGeometry(out, width, height, adjustments, includeCrop)
        return fromPixels(frame.pixels, frame.width, frame.height)
    }

    /** Geometry only (no color): used for the "before" image so it lines up with the edit. */
    fun geometry(source: Bitmap, adjustments: AdjustmentParams, includeCrop: Boolean = true): Bitmap {
        if (!adjustments.hasGeometry) return source
        val frame = ImageEngine.applyGeometry(pixelsOf(source), source.width, source.height, adjustments, includeCrop)
        return fromPixels(frame.pixels, frame.width, frame.height)
    }

    fun fromPixels(pixels: IntArray, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    fun pixelsOf(source: Bitmap): IntArray {
        val pixels = IntArray(source.width * source.height)
        source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        return pixels
    }

    fun histogram(bitmap: Bitmap): Histogram {
        val px = pixelsOf(bitmap)
        return ImageEngine.histogram(px, step = if (px.size > 400_000) 2 else 1)
    }

    fun createThumbnail(source: Bitmap, maxDimension: Int = 512): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxSide
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }
}
