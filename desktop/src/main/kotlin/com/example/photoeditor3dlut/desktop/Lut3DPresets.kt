package com.example.photoeditor3dlut.desktop

import java.io.InputStream
import kotlin.math.pow

/**
 * Built-in 3D LUT presets and .cube file parser.
 *
 * - 15 signature looks (33³ cubes)
 * - 100 subject looks from [LookLibrary] (17³ cubes), grouped by photography subject
 *
 * Cube tables are generated lazily, the first time a look is shown or used.
 */
object Lut3DPresets {
    private const val DEFAULT_SIZE = 33

    private fun luma(r: Float, g: Float, b: Float) = 0.2126f * r + 0.7152f * g + 0.0722f * b
    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun c(v: Float) = v.coerceIn(0f, 1f)

    val allPresets: List<Lut3D> by lazy { signature + LookLibrary.all }

    val signature: List<Lut3D> by lazy {
        listOf(
            createLut("original", "Original") { r, g, b -> Triple(r, g, b) },
            createLut("teal_orange", "Teal & Orange") { r, g, b ->
                val lum = luma(r, g, b)
                val shadowWeight = (1f - lum).pow(1.4f)
                val highlightWeight = lum.pow(1.2f)
                Triple(
                    c(r + highlightWeight * 0.14f - shadowWeight * 0.10f),
                    c(g + highlightWeight * 0.03f + shadowWeight * 0.04f),
                    c(b - highlightWeight * 0.12f + shadowWeight * 0.15f)
                )
            },
            createLut("film_portrait", "Film Portrait") { r, g, b ->
                // Soft warm skin, creamy highlights, slightly desaturated greens.
                val lum = luma(r, g, b)
                val s = smooth(lum) * 0.35f + lum * 0.65f
                val gr = mix(g, lum, 0.18f)
                Triple(
                    c(mix(r, s, 0.25f) * 1.03f + 0.025f),
                    c(mix(gr, s, 0.25f) * 0.99f + 0.02f),
                    c(mix(b, s, 0.25f) * 0.93f + 0.035f)
                )
            },
            createLut("vintage_film", "Vintage Film") { r, g, b ->
                Triple(
                    c(0.04f + r * 0.94f + 0.03f * (1f - b)),
                    c(0.03f + g * 0.91f),
                    c(0.06f + b * 0.80f)
                )
            },
            createLut("golden_hour", "Golden Hour") { r, g, b ->
                Triple(
                    c(r.pow(0.92f) * 1.08f + 0.03f),
                    c(g.pow(0.96f) * 1.01f + 0.01f),
                    c(b.pow(1.12f) * 0.86f)
                )
            },
            createLut("vivid_pop", "Vivid Pop") { r, g, b ->
                val lum = luma(r, g, b)
                val sat = 1.35f
                val rr = lum + (r - lum) * sat
                val gg = lum + (g - lum) * sat
                val bb = lum + (b - lum) * sat
                Triple(c(mix(rr, smooth(rr), 0.4f)), c(mix(gg, smooth(gg), 0.4f)), c(mix(bb, smooth(bb), 0.4f)))
            },
            createLut("nordic_frost", "Nordic Frost") { r, g, b ->
                val lum = luma(r, g, b)
                val d = 0.55f
                Triple(
                    c(mix(r, lum, d) * 0.94f + 0.03f),
                    c(mix(g, lum, d) * 0.99f + 0.04f),
                    c(mix(b, lum, d) * 1.04f + 0.07f)
                )
            },
            createLut("bleach_bypass", "Bleach Bypass") { r, g, b ->
                val lum = luma(r, g, b)
                val ct = smooth(lum)
                val k = 0.55f
                Triple(
                    c(mix(r, ct, k) * 1.02f),
                    c(mix(g, ct, k) * 1.01f),
                    c(mix(b, ct, k) * 0.98f)
                )
            },
            createLut("aurora", "Aurora") { r, g, b ->
                // Teal shadows, magenta-violet highlights.
                val lum = luma(r, g, b)
                val sh = (1f - lum).pow(1.6f)
                val hi = lum.pow(1.6f)
                Triple(
                    c(r - sh * 0.08f + hi * 0.10f),
                    c(g + sh * 0.06f - hi * 0.05f),
                    c(b + sh * 0.10f + hi * 0.12f)
                )
            },
            createLut("cyberpunk_neon", "Cyberpunk") { r, g, b ->
                val lum = luma(r, g, b)
                Triple(
                    c(r * 1.12f + (1f - lum) * 0.08f),
                    c(g * 0.86f + lum * 0.06f),
                    c(b * 1.18f + (1f - lum) * 0.12f)
                )
            },
            createLut("desert_sand", "Desert Sand") { r, g, b ->
                val lum = luma(r, g, b)
                Triple(
                    c(mix(r, lum, 0.3f) * 1.06f + 0.04f),
                    c(mix(g, lum, 0.3f) * 0.98f + 0.03f),
                    c(mix(b, lum, 0.3f) * 0.82f + 0.02f)
                )
            },
            createLut("emerald", "Emerald") { r, g, b ->
                val lum = luma(r, g, b)
                val sh = (1f - lum).pow(1.3f)
                Triple(
                    c(r * 0.95f + 0.01f),
                    c(g * 1.03f + sh * 0.05f),
                    c(b * 0.96f + sh * 0.03f)
                )
            },
            createLut("pastel_matte", "Pastel Matte") { r, g, b ->
                val lum = luma(r, g, b)
                val m = 0.25f
                Triple(
                    c(0.07f + (r * (1f - m) + lum * m) * 0.88f),
                    c(0.06f + (g * (1f - m) + lum * m) * 0.89f),
                    c(0.08f + (b * (1f - m) + lum * m) * 0.90f)
                )
            },
            createLut("moody_bw", "Moody B&W") { r, g, b ->
                val lum = luma(r, g, b).coerceIn(0f, 1f)
                val s = smooth(lum)
                Triple(c(s * 0.96f), c(s * 0.98f), c(s * 1.03f))
            },
            createLut("noir_cinema", "Noir Cinema") { r, g, b ->
                val lum = (0.30f * r + 0.59f * g + 0.11f * b).coerceIn(0f, 1f)
                val s = smooth(smooth(lum) * 0.8f + lum * 0.2f)
                val v = (s * 0.94f + 0.02f)
                Triple(c(v), c(v), c(v * 1.01f))
            }
        )
    }

    private fun createLut(
        id: String,
        name: String,
        size: Int = DEFAULT_SIZE,
        transform: (r: Float, g: Float, b: Float) -> Triple<Float, Float, Float>
    ): Lut3D = Lut3D(id, name, size, LookCategories.SIGNATURE) { buildTable(size, transform) }

    private fun buildTable(
        size: Int,
        transform: (r: Float, g: Float, b: Float) -> Triple<Float, Float, Float>
    ): FloatArray {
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
        return table
    }

    /**
     * Parses a standard Adobe / Resolve .cube 3D LUT file.
     */
    fun parseCube(id: String, name: String, input: InputStream): Lut3D {
        var size = 0
        var title: String? = null
        val values = ArrayList<Float>(35 * 35 * 35 * 3)
        val ws = Regex("\\s+")
        input.bufferedReader().useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                when {
                    line.startsWith("LUT_3D_SIZE") -> size = line.split(ws).last().toInt()
                    line.startsWith("TITLE") -> title = line.substringAfter("TITLE").trim().trim('"').ifBlank { null }
                    line.startsWith("DOMAIN_") || line.startsWith("LUT_1D") || line.startsWith("LUT_3D_INPUT") -> Unit
                    line.first().isLetter() -> Unit
                    else -> {
                        val parts = line.split(ws)
                        if (parts.size >= 3) {
                            values.add(parts[0].toFloat())
                            values.add(parts[1].toFloat())
                            values.add(parts[2].toFloat())
                        }
                    }
                }
            }
        }
        require(size > 1 && values.size == size * size * size * 3) {
            "Invalid .cube 3D LUT file (size=$size, values=${values.size})"
        }
        return Lut3D(id = id, name = title ?: name, size = size, table = values.toFloatArray(), category = LookCategories.CUSTOM)
    }
}
