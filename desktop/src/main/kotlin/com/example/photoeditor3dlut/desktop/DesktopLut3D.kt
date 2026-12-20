package com.example.photoeditor3dlut.desktop

import java.awt.image.BufferedImage
import java.io.InputStream
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class Lut3D(
    val id: String,
    val name: String,
    val size: Int,
    val table: FloatArray
)

data class AdjustmentParams(
    val intensity: Float = 1.0f,
    val exposure: Float = 0.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val warmth: Float = 0.0f
)

object Lut3DPresets {
    private const val DEFAULT_SIZE = 17

    val allPresets: List<Lut3D> by lazy {
        listOf(
            createLut("original", "Original") { r, g, b -> Triple(r, g, b) },
            createLut("teal_orange", "Teal & Orange") { r, g, b ->
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val shadowWeight = (1f - lum).pow(1.4f)
                val highlightWeight = lum.pow(1.2f)
                val nr = (r + highlightWeight * 0.14f - shadowWeight * 0.10f).coerceIn(0f, 1f)
                val ng = (g + highlightWeight * 0.03f + shadowWeight * 0.04f).coerceIn(0f, 1f)
                val nb = (b - highlightWeight * 0.12f + shadowWeight * 0.15f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
            },
            createLut("vintage_film", "Vintage Film") { r, g, b ->
                val nr = (0.04f + r * 0.94f + 0.03f * (1f - b)).coerceIn(0f, 1f)
                val ng = (0.03f + g * 0.91f).coerceIn(0f, 1f)
                val nb = (0.06f + b * 0.80f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
            },
            createLut("moody_bw", "Moody B&W") { r, g, b ->
                val lum = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 1f)
                val c = (lum * lum * (3f - 2f * lum)).coerceIn(0f, 1f)
                Triple((c * 0.96f).coerceIn(0f, 1f), (c * 0.98f).coerceIn(0f, 1f), (c * 1.03f).coerceIn(0f, 1f))
            },
            createLut("golden_hour", "Golden Hour") { r, g, b ->
                Triple(
                    (r.pow(0.92f) * 1.08f + 0.03f).coerceIn(0f, 1f),
                    (g.pow(0.96f) * 1.01f + 0.01f).coerceIn(0f, 1f),
                    (b.pow(1.12f) * 0.86f).coerceIn(0f, 1f)
                )
            },
            createLut("cyberpunk_neon", "Cyberpunk") { r, g, b ->
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                Triple(
                    (r * 1.12f + (1f - lum) * 0.08f).coerceIn(0f, 1f),
                    (g * 0.86f + lum * 0.06f).coerceIn(0f, 1f),
                    (b * 1.18f + (1f - lum) * 0.12f).coerceIn(0f, 1f)
                )
            },
            createLut("pastel_matte", "Pastel Matte") { r, g, b ->
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val mix = 0.25f
                Triple(
                    (0.07f + (r * (1f - mix) + lum * mix) * 0.88f).coerceIn(0f, 1f),
                    (0.06f + (g * (1f - mix) + lum * mix) * 0.89f).coerceIn(0f, 1f),
                    (0.08f + (b * (1f - mix) + lum * mix) * 0.90f).coerceIn(0f, 1f)
                )
            }
        )
    }

    private inline fun createLut(
        id: String,
        name: String,
        size: Int = DEFAULT_SIZE,
        transform: (r: Float, g: Float, b: Float) -> Triple<Float, Float, Float>
    ): Lut3D {
        val table = FloatArray(size * size * size * 3)
        val maxIdx = (size - 1).toFloat()
        var idx = 0
        for (b in 0 until size) {
            val bf = b / maxIdx
            for (g in 0 until size) {
                val gf = g / maxIdx
                for (r in 0 until size) {
                    val rf = r / maxIdx
                    val (or, og, ob) = transform(rf, gf, bf)
                    table[idx++] = or
                    table[idx++] = og
                    table[idx++] = ob
                }
            }
        }
        return Lut3D(id = id, name = name, size = size, table = table)
    }

    fun parseCube(id: String, name: String, input: InputStream): Lut3D {
        var size = 0
        val values = mutableListOf<Float>()
        input.bufferedReader().useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("LUT_3D_SIZE")) {
                    size = line.split(Regex("\\s+")).last().toInt()
                    continue
                }
                if (line.startsWith("TITLE") || line.startsWith("DOMAIN_")) continue
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 3) {
                    values.add(parts[0].toFloat())
                    values.add(parts[1].toFloat())
                    values.add(parts[2].toFloat())
                }
            }
        }
        require(size > 1 && values.size == size * size * size * 3) {
            "Invalid .cube 3D LUT file"
        }
        return Lut3D(id = id, name = name, size = size, table = values.toFloatArray())
    }
}

object DesktopLut3DProcessor {

    fun apply(
        source: BufferedImage,
        lut: Lut3D,
        adjustments: AdjustmentParams = AdjustmentParams()
    ): BufferedImage {
        val width = source.width
        val height = source.height
        val pixels = source.getRGB(0, 0, width, height, null, 0, width)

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

                r += (lutR - r) * intensity
                g += (lutG - g) * intensity
                b += (lutB - b) * intensity
            }

            val outR = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val outG = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            val outB = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            pixels[i] = (a shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        val out = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        out.setRGB(0, 0, width, height, pixels, 0, width)
        return out
    }

    fun scaleForPreview(source: BufferedImage, maxDimension: Int = 900): BufferedImage {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toDouble() / maxSide
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g2 = scaled.createGraphics()
        g2.drawImage(source, 0, 0, w, h, null)
        g2.dispose()
        return scaled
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
