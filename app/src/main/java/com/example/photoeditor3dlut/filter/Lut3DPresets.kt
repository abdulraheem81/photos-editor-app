package com.example.photoeditor3dlut.filter

import java.io.InputStream
import kotlin.math.pow

/**
 * Built-in 3D LUT presets (17x17x17 cubes) and .cube file parser.
 */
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
                // S-curve contrast
                val c = (lum * lum * (3f - 2f * lum)).coerceIn(0f, 1f)
                val nr = (c * 0.96f).coerceIn(0f, 1f)
                val ng = (c * 0.98f).coerceIn(0f, 1f)
                val nb = (c * 1.03f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
            },
            createLut("golden_hour", "Golden Hour") { r, g, b ->
                val nr = (r.pow(0.92f) * 1.08f + 0.03f).coerceIn(0f, 1f)
                val ng = (g.pow(0.96f) * 1.01f + 0.01f).coerceIn(0f, 1f)
                val nb = (b.pow(1.12f) * 0.86f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
            },
            createLut("cyberpunk_neon", "Cyberpunk") { r, g, b ->
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val nr = (r * 1.12f + (1f - lum) * 0.08f).coerceIn(0f, 1f)
                val ng = (g * 0.86f + lum * 0.06f).coerceIn(0f, 1f)
                val nb = (b * 1.18f + (1f - lum) * 0.12f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
            },
            createLut("pastel_matte", "Pastel Matte") { r, g, b ->
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                val mix = 0.25f
                val nr = (0.07f + (r * (1f - mix) + lum * mix) * 0.88f).coerceIn(0f, 1f)
                val ng = (0.06f + (g * (1f - mix) + lum * mix) * 0.89f).coerceIn(0f, 1f)
                val nb = (0.08f + (b * (1f - mix) + lum * mix) * 0.90f).coerceIn(0f, 1f)
                Triple(nr, ng, nb)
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

    /**
     * Parses a standard Adobe .cube 3D LUT file.
     */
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
            "Invalid .cube 3D LUT file (size=$size, values=${values.size})"
        }
        return Lut3D(id = id, name = name, size = size, table = values.toFloatArray())
    }
}
