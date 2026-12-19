package com.example.photoeditor3dlut.filter

import android.graphics.Bitmap
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Applies 3D LUT presets and color adjustments to Android Bitmaps using trilinear interpolation.
 */
object Lut3DProcessor {

    fun apply(
        source: Bitmap,
        lut: Lut3D,
        adjustments: AdjustmentParams = AdjustmentParams()
    ): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val size = lut.size
        val maxIdx = size - 1
        val table = lut.table
        val intensity = adjustments.intensity.coerceIn(0f, 1f)
        val exposureMul = 2f.pow(adjustments.exposure)
        val contrast = adjustments.contrast
        val saturation = adjustments.saturation
        val warmth = adjustments.warmth

        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            var r = ((px ushr 16) and 0xFF) / 255f
            var g = ((px ushr 8) and 0xFF) / 255f
            var b = (px and 0xFF) / 255f

            // 1. Pre-adjustments (exposure, warmth, contrast, saturation)
            if (exposureMul != 1f) {
                r *= exposureMul
                g *= exposureMul
                b *= exposureMul
            }
            if (warmth != 0f) {
                r += warmth * 0.12f
                b -= warmth * 0.12f
            }
            if (contrast != 1f) {
                r = (r - 0.5f) * contrast + 0.5f
                g = (g - 0.5f) * contrast + 0.5f
                b = (b - 0.5f) * contrast + 0.5f
            }
            if (saturation != 1f) {
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                r = lum + (r - lum) * saturation
                g = lum + (g - lum) * saturation
                b = lum + (b - lum) * saturation
            }

            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)

            // 2. 3D LUT trilinear interpolation
            if (intensity > 0f && lut.id != "original") {
                val rf = r * maxIdx
                val gf = g * maxIdx
                val bf = b * maxIdx

                val r0 = floor(rf).toInt().coerceIn(0, maxIdx)
                val g0 = floor(gf).toInt().coerceIn(0, maxIdx)
                val b0 = floor(bf).toInt().coerceIn(0, maxIdx)

                val r1 = min(r0 + 1, maxIdx)
                val g1 = min(g0 + 1, maxIdx)
                val b1 = min(b0 + 1, maxIdx)

                val dr = rf - r0
                val dg = gf - g0
                val db = bf - b0

                val c000 = sample(table, size, r0, g0, b0)
                val c100 = sample(table, size, r1, g0, b0)
                val c010 = sample(table, size, r0, g1, b0)
                val c110 = sample(table, size, r1, g1, b0)
                val c001 = sample(table, size, r0, g0, b1)
                val c101 = sample(table, size, r1, g0, b1)
                val c011 = sample(table, size, r0, g1, b1)
                val c111 = sample(table, size, r1, g1, b1)

                val lutR = trilinear(c000.r, c100.r, c010.r, c110.r, c001.r, c101.r, c011.r, c111.r, dr, dg, db)
                val lutG = trilinear(c000.g, c100.g, c010.g, c110.g, c001.g, c101.g, c011.g, c111.g, dr, dg, db)
                val lutB = trilinear(c000.b, c100.b, c010.b, c110.b, c001.b, c101.b, c011.b, c111.b, dr, dg, db)

                r = r + (lutR - r) * intensity
                g = g + (lutG - g) * intensity
                b = b + (lutB - b) * intensity
            }

            val outR = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val outG = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val outB = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            pixels[i] = (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    fun createThumbnail(source: Bitmap, maxDimension: Int = 512): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxSide
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private data class Rgb(val r: Float, val g: Float, val b: Float)

    private fun sample(table: FloatArray, size: Int, r: Int, g: Int, b: Int): Rgb {
        val idx = (r + g * size + b * size * size) * 3
        return Rgb(table[idx], table[idx + 1], table[idx + 2])
    }

    private fun trilinear(
        c000: Float, c100: Float, c010: Float, c110: Float,
        c001: Float, c101: Float, c011: Float, c111: Float,
        dr: Float, dg: Float, db: Float
    ): Float {
        val c00 = c000 + (c100 - c000) * dr
        val c10 = c010 + (c110 - c010) * dr
        val c01 = c001 + (c101 - c001) * dr
        val c11 = c011 + (c111 - c011) * dr

        val c0 = c00 + (c10 - c00) * dg
        val c1 = c01 + (c11 - c01) * dg

        return c0 + (c1 - c0) * db
    }
}
