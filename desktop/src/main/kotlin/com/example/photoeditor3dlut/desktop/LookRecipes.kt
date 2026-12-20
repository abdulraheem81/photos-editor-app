package com.example.photoeditor3dlut.desktop

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A color look described by a handful of photographic controls. It is baked into a 3D LUT
 * the first time it is used.
 */
class LookRecipe(
    val exposure: Float = 0f,        // stops
    val contrast: Float = 0f,        // -1..1   (+ S-curve, - flatter)
    val saturation: Float = 1f,      // 0..2
    val vibrance: Float = 0f,        // -1..1   (protects already saturated colors)
    val warmth: Float = 0f,          // -1..1   (+ amber, - blue)
    val tint: Float = 0f,            // -1..1   (+ magenta, - green)
    val lift: Float = 0f,            // 0..0.25 raise blacks (matte)
    val crush: Float = 0f,           // 0..0.15 deepen blacks
    val rolloff: Float = 0f,         // 0..1    soften highlights
    val shadowColor: Int = 0x808080, // split toning
    val shadowAmount: Float = 0f,
    val highlightColor: Int = 0x808080,
    val highlightAmount: Float = 0f,
    val greens: Float = 0f,          // -1..1   saturation of foliage
    val greenShift: Float = 0f,      // -1..1   foliage hue (+ yellow, - teal)
    val blues: Float = 0f,           // -1..1   saturation of skies & water
    val blueShift: Float = 0f,       // -1..1   sky hue (+ cyan, - deep blue)
    val skin: Float = 0f,            // -1..1   warmth/clarity of skin & orange tones
    val mono: Boolean = false,       // black & white
    val monoMix: FloatArray = floatArrayOf(0.30f, 0.59f, 0.11f)
) {
    fun apply(r0: Float, g0: Float, b0: Float): Triple<Float, Float, Float> {
        var r = r0
        var g = g0
        var b = b0

        // 1. Exposure & white balance
        if (exposure != 0f) {
            val m = 2f.pow(exposure)
            r *= m; g *= m; b *= m
        }
        r += warmth * 0.085f + tint * 0.025f
        g -= tint * 0.055f
        b += -warmth * 0.085f + tint * 0.025f
        r = c01(r); g = c01(g); b = c01(b)

        // 2. Selective color (HSV)
        if (greens != 0f || greenShift != 0f || blues != 0f || blueShift != 0f || skin != 0f) {
            val hsv = rgbToHsv(r, g, b)
            var h = hsv[0]
            var s = hsv[1]
            var v = hsv[2]
            val wG = bell(h, 105f, 42f) * s.coerceAtMost(0.6f) / 0.6f
            val wB = bell(h, 212f, 38f)
            val wS = bell(h, 26f, 22f)
            s *= (1f + greens * wG) * (1f + blues * wB) * (1f + skin * 0.35f * wS)
            h += greenShift * 22f * wG - blueShift * 18f * wB - skin * 4f * wS
            v *= 1f + skin * 0.04f * wS
            val out = hsvToRgb(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
            r = out[0]; g = out[1]; b = out[2]
        }

        // 3. Saturation, vibrance or black & white
        if (mono) {
            val sum = monoMix[0] + monoMix[1] + monoMix[2]
            val l = c01((r * monoMix[0] + g * monoMix[1] + b * monoMix[2]) / sum)
            r = l; g = l; b = l
        } else {
            val l = luma(r, g, b)
            if (saturation != 1f) {
                r = l + (r - l) * saturation; g = l + (g - l) * saturation; b = l + (b - l) * saturation
            }
            if (vibrance != 0f) {
                val sat = (max(r, max(g, b)) - min(r, min(g, b))).coerceIn(0f, 1f)
                val k = (1f + vibrance * (1f - sat) * 1.1f).coerceAtLeast(0f)
                val l2 = luma(r, g, b)
                r = l2 + (r - l2) * k; g = l2 + (g - l2) * k; b = l2 + (b - l2) * k
            }
            r = c01(r); g = c01(g); b = c01(b)
        }

        // 4. Tone curve
        r = curve(r); g = curve(g); b = curve(b)

        // 5. Split toning (shadows / highlights)
        if (shadowAmount != 0f || highlightAmount != 0f) {
            val l = luma(r, g, b)
            // Mono toning reaches into the mid-tones; color grading stays in shadows/highlights.
            val sw = (if (mono) (1f - l) else (1f - l) * (1f - l)) * shadowAmount * 0.9f
            val hw = (if (mono) l else l * l) * highlightAmount * 0.7f
            r += (ch(shadowColor, 16) - 0.5f) * sw + (ch(highlightColor, 16) - 0.5f) * hw
            g += (ch(shadowColor, 8) - 0.5f) * sw + (ch(highlightColor, 8) - 0.5f) * hw
            b += (ch(shadowColor, 0) - 0.5f) * sw + (ch(highlightColor, 0) - 0.5f) * hw
        }
        return Triple(c01(r), c01(g), c01(b))
    }

    private fun curve(x0: Float): Float {
        var x = c01(x0)
        if (contrast > 0f) {
            val s = x * x * (3f - 2f * x)
            x += (s - x) * contrast
        } else if (contrast < 0f) {
            x += (0.5f - x) * (-contrast) * 0.45f
        }
        if (rolloff > 0f) x *= 1f - rolloff * 0.2f * x * x
        if (crush > 0f) x = ((x - crush) / (1f - crush)).coerceAtLeast(0f)
        if (lift > 0f) x = lift + x * (1f - lift)
        return x
    }

    private companion object {
        fun c01(v: Float) = v.coerceIn(0f, 1f)
        fun luma(r: Float, g: Float, b: Float) = 0.2126f * r + 0.7152f * g + 0.0722f * b
        fun ch(rgb: Int, shift: Int) = ((rgb shr shift) and 0xFF) / 255f
        fun bell(h: Float, center: Float, width: Float): Float {
            var d = abs(h - center)
            if (d > 180f) d = 360f - d
            val t = d / width
            return exp(-t * t)
        }

        fun rgbToHsv(r: Float, g: Float, b: Float): FloatArray {
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val d = mx - mn
            val h = when {
                d <= 1e-6f -> 0f
                mx == r -> 60f * (((g - b) / d) % 6f)
                mx == g -> 60f * (((b - r) / d) + 2f)
                else -> 60f * (((r - g) / d) + 4f)
            }
            return floatArrayOf(if (h < 0) h + 360f else h, if (mx <= 1e-6f) 0f else d / mx, mx)
        }

        fun hsvToRgb(h: Float, s: Float, v: Float): FloatArray {
            val c = v * s
            val x = c * (1f - abs((h / 60f) % 2f - 1f))
            val m = v - c
            val (r, g, b) = when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            return floatArrayOf(r + m, g + m, b + m)
        }
    }
}

/** Photography subjects used to group the looks. */
object LookCategories {
    const val SIGNATURE = "Signature"
    const val PORTRAIT = "Portrait"
    const val LANDSCAPE = "Landscape"
    const val STREET = "Street"
    const val NIGHT = "Night & City"
    const val FOOD = "Food"
    const val WEDDING = "Wedding"
    const val TRAVEL = "Travel"
    const val NATURE = "Nature & Wildlife"
    const val ARCHITECTURE = "Architecture"
    const val MONO = "Black & White"
    const val CUSTOM = "Custom"

    val ordered = listOf(SIGNATURE, PORTRAIT, LANDSCAPE, STREET, NIGHT, FOOD, WEDDING, TRAVEL, NATURE, ARCHITECTURE, MONO, CUSTOM)
}

/** 100 subject-specific looks: 10 per photography subject. */
object LookLibrary {
    private const val SIZE = 17

    private class Entry(val id: String, val name: String, val category: String, val recipe: LookRecipe)

    private fun e(id: String, name: String, category: String, recipe: LookRecipe) = Entry(id, name, category, recipe)

    private val entries: List<Entry> = with(LookCategories) {
        listOf(
            // ------------------------------------------------------------------ Portrait
            e("pt_soft_skin", "Soft Skin", PORTRAIT, LookRecipe(contrast = -0.15f, lift = 0.03f, warmth = 0.08f, skin = 0.35f, saturation = 0.95f, rolloff = 0.4f)),
            e("pt_warm_glow", "Warm Glow", PORTRAIT, LookRecipe(warmth = 0.28f, skin = 0.4f, contrast = 0.1f, highlightColor = 0xFFD9A0, highlightAmount = 0.35f, rolloff = 0.3f)),
            e("pt_clean_studio", "Clean Studio", PORTRAIT, LookRecipe(exposure = 0.08f, contrast = 0.15f, saturation = 0.92f, skin = 0.2f, rolloff = 0.5f)),
            e("pt_peach_pastel", "Peach Pastel", PORTRAIT, LookRecipe(lift = 0.07f, contrast = -0.25f, warmth = 0.12f, tint = 0.08f, saturation = 0.85f, highlightColor = 0xFFC8B0, highlightAmount = 0.4f)),
            e("pt_golden_skin", "Golden Skin", PORTRAIT, LookRecipe(warmth = 0.2f, skin = 0.55f, vibrance = 0.15f, contrast = 0.12f, shadowColor = 0x5A4030, shadowAmount = 0.2f)),
            e("pt_matte", "Matte Portrait", PORTRAIT, LookRecipe(lift = 0.09f, contrast = 0.05f, saturation = 0.82f, skin = 0.15f, shadowColor = 0x4A4F60, shadowAmount = 0.25f)),
            e("pt_cool_editorial", "Cool Editorial", PORTRAIT, LookRecipe(warmth = -0.15f, contrast = 0.25f, saturation = 0.8f, skin = 0.25f, shadowColor = 0x2E4A63, shadowAmount = 0.35f)),
            e("pt_rosy_film", "Rosy Film", PORTRAIT, LookRecipe(tint = 0.15f, lift = 0.05f, warmth = 0.06f, contrast = 0.08f, highlightColor = 0xFFB8C8, highlightAmount = 0.35f, greens = -0.3f)),
            e("pt_high_key", "High-Key Bright", PORTRAIT, LookRecipe(exposure = 0.3f, contrast = -0.1f, rolloff = 0.7f, saturation = 0.9f, skin = 0.2f)),
            e("pt_moody", "Moody Portrait", PORTRAIT, LookRecipe(exposure = -0.15f, contrast = 0.35f, saturation = 0.75f, crush = 0.03f, skin = 0.25f, shadowColor = 0x30384A, shadowAmount = 0.4f)),

            // ------------------------------------------------------------------ Landscape
            e("ls_vivid_earth", "Vivid Earth", LANDSCAPE, LookRecipe(vibrance = 0.4f, contrast = 0.25f, greens = 0.25f, blues = 0.25f, rolloff = 0.3f)),
            e("ls_golden_valley", "Golden Valley", LANDSCAPE, LookRecipe(warmth = 0.3f, greenShift = 0.4f, contrast = 0.15f, highlightColor = 0xFFCF8A, highlightAmount = 0.4f)),
            e("ls_alpine_blue", "Alpine Blue", LANDSCAPE, LookRecipe(warmth = -0.18f, blues = 0.35f, blueShift = -0.3f, contrast = 0.2f, rolloff = 0.4f, greens = -0.15f)),
            e("ls_desert_heat", "Desert Heat", LANDSCAPE, LookRecipe(warmth = 0.35f, saturation = 1.1f, contrast = 0.2f, blues = -0.2f, skin = 0.3f, shadowColor = 0x6A4A30, shadowAmount = 0.25f)),
            e("ls_misty_morning", "Misty Morning", LANDSCAPE, LookRecipe(lift = 0.1f, contrast = -0.3f, saturation = 0.7f, warmth = -0.05f, highlightColor = 0xE8EEF5, highlightAmount = 0.3f)),
            e("ls_autumn_fire", "Autumn Fire", LANDSCAPE, LookRecipe(warmth = 0.22f, greenShift = 0.85f, greens = 0.2f, skin = 0.4f, contrast = 0.2f, vibrance = 0.2f)),
            e("ls_emerald_hills", "Emerald Hills", LANDSCAPE, LookRecipe(greens = 0.45f, greenShift = -0.25f, contrast = 0.15f, vibrance = 0.15f, shadowColor = 0x2A4A40, shadowAmount = 0.2f)),
            e("ls_coastal", "Coastal Breeze", LANDSCAPE, LookRecipe(blues = 0.3f, blueShift = 0.35f, exposure = 0.1f, lift = 0.03f, warmth = -0.05f, contrast = 0.05f)),
            e("ls_storm_drama", "Storm Drama", LANDSCAPE, LookRecipe(contrast = 0.5f, saturation = 0.7f, exposure = -0.1f, crush = 0.04f, blues = 0.2f, shadowColor = 0x2A3A4A, shadowAmount = 0.35f, rolloff = 0.3f)),
            e("ls_sunset_glow", "Sunset Glow", LANDSCAPE, LookRecipe(warmth = 0.3f, tint = 0.1f, vibrance = 0.3f, skin = 0.4f, highlightColor = 0xFFB070, highlightAmount = 0.45f, shadowColor = 0x503070, shadowAmount = 0.3f)),

            // ------------------------------------------------------------------ Street
            e("st_gritty", "Gritty Street", STREET, LookRecipe(contrast = 0.45f, saturation = 0.7f, crush = 0.04f, warmth = -0.05f, shadowColor = 0x3A4248, shadowAmount = 0.3f)),
            e("st_urban_teal", "Urban Teal", STREET, LookRecipe(shadowColor = 0x1F5A66, shadowAmount = 0.5f, highlightColor = 0xFFC890, highlightAmount = 0.3f, contrast = 0.2f, skin = 0.25f, greens = -0.3f)),
            e("st_faded_concrete", "Faded Concrete", STREET, LookRecipe(lift = 0.1f, saturation = 0.65f, contrast = 0.1f, warmth = -0.04f)),
            e("st_warm_street", "Warm Street Film", STREET, LookRecipe(warmth = 0.18f, lift = 0.04f, contrast = 0.15f, greens = -0.2f, greenShift = 0.3f, highlightColor = 0xFFE0A8, highlightAmount = 0.3f)),
            e("st_neon_alley", "Neon Alley", STREET, LookRecipe(tint = 0.15f, contrast = 0.3f, vibrance = 0.35f, shadowColor = 0x402070, shadowAmount = 0.45f, highlightColor = 0x60E0FF, highlightAmount = 0.2f)),
            e("st_overcast", "Overcast Grey", STREET, LookRecipe(saturation = 0.55f, contrast = 0.2f, warmth = -0.1f, lift = 0.04f, rolloff = 0.4f)),
            e("st_documentary", "Documentary", STREET, LookRecipe(contrast = 0.25f, saturation = 0.85f, skin = 0.15f, rolloff = 0.35f, crush = 0.02f)),
            e("st_summer", "Summer Street", STREET, LookRecipe(exposure = 0.12f, warmth = 0.15f, vibrance = 0.3f, blues = 0.2f, contrast = 0.1f)),
            e("st_cold_metro", "Cold Metro", STREET, LookRecipe(warmth = -0.3f, tint = -0.05f, contrast = 0.3f, saturation = 0.75f, shadowColor = 0x203850, shadowAmount = 0.35f)),
            e("st_cross_process", "Cross Process", STREET, LookRecipe(contrast = 0.35f, tint = -0.1f, saturation = 1.15f, shadowColor = 0x205070, shadowAmount = 0.4f, highlightColor = 0xFFF080, highlightAmount = 0.45f)),

            // ------------------------------------------------------------------ Night & City
            e("nt_neon_nights", "Neon Nights", NIGHT, LookRecipe(tint = 0.2f, vibrance = 0.45f, contrast = 0.25f, shadowColor = 0x3A1A80, shadowAmount = 0.5f, highlightColor = 0xFF70C0, highlightAmount = 0.25f)),
            e("nt_tungsten", "Tungsten Glow", NIGHT, LookRecipe(warmth = 0.35f, contrast = 0.2f, rolloff = 0.5f, highlightColor = 0xFFC070, highlightAmount = 0.4f, crush = 0.02f)),
            e("nt_blue_hour", "Blue Hour", NIGHT, LookRecipe(warmth = -0.25f, blues = 0.35f, contrast = 0.15f, highlightColor = 0xFFC890, highlightAmount = 0.35f, shadowColor = 0x1A2A60, shadowAmount = 0.45f)),
            e("nt_cyber_teal", "Cyber Teal", NIGHT, LookRecipe(shadowColor = 0x00606A, shadowAmount = 0.55f, highlightColor = 0xFF9040, highlightAmount = 0.35f, contrast = 0.3f, saturation = 1.1f, greens = -0.4f)),
            e("nt_midnight", "Midnight Blue", NIGHT, LookRecipe(exposure = -0.2f, warmth = -0.35f, saturation = 0.7f, contrast = 0.3f, crush = 0.04f, shadowColor = 0x101A40, shadowAmount = 0.4f)),
            e("nt_city_lights", "City Lights", NIGHT, LookRecipe(contrast = 0.3f, vibrance = 0.3f, rolloff = 0.6f, warmth = 0.05f, crush = 0.03f, highlightColor = 0xFFD8A0, highlightAmount = 0.3f)),
            e("nt_sodium", "Sodium Orange", NIGHT, LookRecipe(warmth = 0.4f, tint = -0.05f, saturation = 0.9f, contrast = 0.25f, shadowColor = 0x3A2A20, shadowAmount = 0.3f, blues = -0.4f)),
            e("nt_purple_haze", "Purple Haze", NIGHT, LookRecipe(tint = 0.3f, lift = 0.05f, contrast = 0.15f, shadowColor = 0x4A2A70, shadowAmount = 0.45f, highlightColor = 0xE0B0FF, highlightAmount = 0.3f)),
            e("nt_noir", "Night Noir", NIGHT, LookRecipe(saturation = 0.35f, contrast = 0.45f, crush = 0.05f, warmth = -0.1f, shadowColor = 0x182838, shadowAmount = 0.35f, rolloff = 0.4f)),
            e("nt_rainy", "Rainy Night", NIGHT, LookRecipe(warmth = -0.15f, saturation = 0.8f, lift = 0.04f, contrast = 0.2f, shadowColor = 0x203A48, shadowAmount = 0.4f, highlightColor = 0xFFB890, highlightAmount = 0.3f)),

            // ------------------------------------------------------------------ Food
            e("fd_fresh", "Fresh & Bright", FOOD, LookRecipe(exposure = 0.18f, vibrance = 0.35f, greens = 0.3f, contrast = 0.1f, rolloff = 0.4f)),
            e("fd_warm_kitchen", "Warm Kitchen", FOOD, LookRecipe(warmth = 0.22f, skin = 0.4f, vibrance = 0.2f, contrast = 0.15f, highlightColor = 0xFFE0B0, highlightAmount = 0.3f)),
            e("fd_rustic", "Rustic Table", FOOD, LookRecipe(warmth = 0.15f, saturation = 0.85f, contrast = 0.3f, crush = 0.03f, shadowColor = 0x4A3020, shadowAmount = 0.35f)),
            e("fd_clean_plate", "Clean Plate", FOOD, LookRecipe(exposure = 0.12f, warmth = -0.05f, contrast = 0.12f, saturation = 1.05f, rolloff = 0.6f)),
            e("fd_juicy", "Juicy Pop", FOOD, LookRecipe(vibrance = 0.5f, saturation = 1.1f, contrast = 0.2f, skin = 0.35f, greens = 0.2f)),
            e("fd_coffee", "Coffee House", FOOD, LookRecipe(warmth = 0.2f, lift = 0.05f, saturation = 0.8f, contrast = 0.2f, shadowColor = 0x3A2A20, shadowAmount = 0.4f, highlightColor = 0xFFE0C0, highlightAmount = 0.25f)),
            e("fd_bakery", "Bakery Gold", FOOD, LookRecipe(warmth = 0.3f, skin = 0.5f, exposure = 0.08f, contrast = 0.1f, highlightColor = 0xFFD890, highlightAmount = 0.35f)),
            e("fd_green_market", "Green Market", FOOD, LookRecipe(greens = 0.5f, greenShift = -0.1f, vibrance = 0.25f, exposure = 0.08f, contrast = 0.15f)),
            e("fd_dark_moody", "Dark & Moody", FOOD, LookRecipe(exposure = -0.2f, contrast = 0.35f, saturation = 0.85f, crush = 0.04f, warmth = 0.08f, shadowColor = 0x2A2420, shadowAmount = 0.35f)),
            e("fd_dessert", "Dessert Pastel", FOOD, LookRecipe(exposure = 0.15f, lift = 0.06f, contrast = -0.15f, tint = 0.1f, saturation = 0.9f, highlightColor = 0xFFD0E0, highlightAmount = 0.35f)),

            // ------------------------------------------------------------------ Wedding
            e("wd_ivory", "Ivory Dream", WEDDING, LookRecipe(exposure = 0.12f, warmth = 0.1f, lift = 0.04f, contrast = -0.05f, saturation = 0.88f, rolloff = 0.6f, highlightColor = 0xFFF0D8, highlightAmount = 0.4f)),
            e("wd_blush", "Romantic Blush", WEDDING, LookRecipe(tint = 0.12f, warmth = 0.08f, lift = 0.05f, skin = 0.3f, highlightColor = 0xFFC8D0, highlightAmount = 0.4f, greens = -0.2f)),
            e("wd_bright_airy", "Bright & Airy", WEDDING, LookRecipe(exposure = 0.3f, contrast = -0.15f, saturation = 0.85f, warmth = 0.05f, rolloff = 0.7f, greens = -0.25f, greenShift = 0.3f)),
            e("wd_golden_vows", "Golden Vows", WEDDING, LookRecipe(warmth = 0.25f, skin = 0.4f, contrast = 0.12f, highlightColor = 0xFFD8A0, highlightAmount = 0.4f, rolloff = 0.4f)),
            e("wd_timeless", "Timeless Film", WEDDING, LookRecipe(lift = 0.06f, saturation = 0.78f, warmth = 0.08f, contrast = 0.15f, greens = -0.3f, greenShift = 0.4f, shadowColor = 0x50483C, shadowAmount = 0.3f)),
            e("wd_champagne", "Champagne", WEDDING, LookRecipe(warmth = 0.15f, tint = 0.04f, saturation = 0.8f, lift = 0.04f, highlightColor = 0xFFE8C0, highlightAmount = 0.45f)),
            e("wd_soft_matte", "Soft Matte", WEDDING, LookRecipe(lift = 0.1f, contrast = -0.1f, saturation = 0.85f, skin = 0.2f, rolloff = 0.4f)),
            e("wd_garden", "Garden Party", WEDDING, LookRecipe(greens = 0.25f, greenShift = 0.2f, exposure = 0.12f, skin = 0.3f, warmth = 0.08f, rolloff = 0.5f)),
            e("wd_elegant", "Elegant Muted", WEDDING, LookRecipe(saturation = 0.6f, contrast = 0.2f, warmth = 0.04f, skin = 0.3f, shadowColor = 0x40404C, shadowAmount = 0.25f)),
            e("wd_reception", "Evening Reception", WEDDING, LookRecipe(warmth = 0.28f, contrast = 0.2f, rolloff = 0.5f, skin = 0.3f, shadowColor = 0x3A2840, shadowAmount = 0.3f, highlightColor = 0xFFC890, highlightAmount = 0.3f)),

            // ------------------------------------------------------------------ Travel
            e("tr_wanderlust", "Wanderlust", TRAVEL, LookRecipe(warmth = 0.12f, vibrance = 0.3f, contrast = 0.15f, shadowColor = 0x2A4A5A, shadowAmount = 0.25f, highlightColor = 0xFFD8A0, highlightAmount = 0.25f)),
            e("tr_tropical", "Tropical", TRAVEL, LookRecipe(vibrance = 0.45f, blues = 0.4f, blueShift = 0.45f, greens = 0.3f, greenShift = -0.15f, exposure = 0.1f)),
            e("tr_mediterranean", "Mediterranean", TRAVEL, LookRecipe(warmth = 0.18f, blues = 0.4f, blueShift = -0.2f, contrast = 0.2f, skin = 0.3f, rolloff = 0.3f)),
            e("tr_nordic", "Nordic Light", TRAVEL, LookRecipe(warmth = -0.12f, saturation = 0.72f, lift = 0.05f, contrast = 0.1f, highlightColor = 0xE8F0FF, highlightAmount = 0.3f)),
            e("tr_safari", "Safari", TRAVEL, LookRecipe(warmth = 0.3f, greenShift = 0.6f, greens = -0.1f, contrast = 0.2f, skin = 0.3f, shadowColor = 0x5A4428, shadowAmount = 0.3f)),
            e("tr_old_town", "Old Town", TRAVEL, LookRecipe(warmth = 0.15f, saturation = 0.8f, lift = 0.05f, contrast = 0.18f, shadowColor = 0x4A3A30, shadowAmount = 0.3f, greens = -0.2f)),
            e("tr_island_blue", "Island Blue", TRAVEL, LookRecipe(blues = 0.5f, blueShift = 0.3f, exposure = 0.12f, warmth = -0.05f, vibrance = 0.2f, rolloff = 0.4f)),
            e("tr_monsoon", "Monsoon", TRAVEL, LookRecipe(greens = 0.3f, greenShift = -0.3f, warmth = -0.1f, contrast = 0.2f, saturation = 0.85f, shadowColor = 0x203A38, shadowAmount = 0.35f)),
            e("tr_road_trip", "Road Trip", TRAVEL, LookRecipe(warmth = 0.2f, lift = 0.05f, contrast = 0.15f, blues = 0.15f, highlightColor = 0xFFD090, highlightAmount = 0.35f, greens = -0.15f)),
            e("tr_postcard", "Postcard", TRAVEL, LookRecipe(vibrance = 0.4f, saturation = 1.1f, contrast = 0.25f, blues = 0.25f, rolloff = 0.35f)),

            // ------------------------------------------------------------------ Nature & Wildlife
            e("nw_forest_deep", "Forest Deep", NATURE, LookRecipe(greens = 0.3f, greenShift = -0.35f, contrast = 0.25f, exposure = -0.08f, shadowColor = 0x1A3A2A, shadowAmount = 0.35f)),
            e("nw_wildlife", "Wildlife Natural", NATURE, LookRecipe(vibrance = 0.15f, contrast = 0.18f, warmth = 0.05f, rolloff = 0.4f)),
            e("nw_spring", "Spring Bloom", NATURE, LookRecipe(exposure = 0.12f, vibrance = 0.35f, greens = 0.25f, greenShift = 0.15f, tint = 0.06f, lift = 0.03f)),
            e("nw_ocean_deep", "Ocean Deep", NATURE, LookRecipe(blues = 0.45f, blueShift = -0.25f, warmth = -0.15f, contrast = 0.25f, shadowColor = 0x0A2A48, shadowAmount = 0.35f)),
            e("nw_savanna", "Savanna Gold", NATURE, LookRecipe(warmth = 0.3f, greenShift = 0.7f, skin = 0.4f, contrast = 0.2f, highlightColor = 0xFFD080, highlightAmount = 0.35f)),
            e("nw_moss_fern", "Moss & Fern", NATURE, LookRecipe(greens = 0.2f, greenShift = 0.3f, saturation = 0.85f, lift = 0.05f, contrast = 0.1f, shadowColor = 0x2A3A20, shadowAmount = 0.3f)),
            e("nw_feather", "Feather Vivid", NATURE, LookRecipe(vibrance = 0.5f, contrast = 0.22f, blues = 0.2f, skin = 0.2f, rolloff = 0.4f)),
            e("nw_winter_frost", "Winter Frost", NATURE, LookRecipe(warmth = -0.3f, saturation = 0.7f, exposure = 0.12f, rolloff = 0.6f, highlightColor = 0xE0F0FF, highlightAmount = 0.4f, shadowColor = 0x304060, shadowAmount = 0.3f)),
            e("nw_jungle", "Jungle", NATURE, LookRecipe(greens = 0.45f, greenShift = -0.15f, contrast = 0.3f, vibrance = 0.2f, warmth = 0.05f, crush = 0.03f)),
            e("nw_macro_pop", "Macro Pop", NATURE, LookRecipe(vibrance = 0.45f, saturation = 1.08f, contrast = 0.28f, rolloff = 0.3f)),

            // ------------------------------------------------------------------ Architecture
            e("ar_clean_lines", "Clean Lines", ARCHITECTURE, LookRecipe(contrast = 0.25f, saturation = 0.85f, warmth = -0.03f, rolloff = 0.5f, blues = 0.15f)),
            e("ar_concrete_cool", "Concrete Cool", ARCHITECTURE, LookRecipe(warmth = -0.18f, saturation = 0.6f, contrast = 0.3f, shadowColor = 0x2A3848, shadowAmount = 0.3f)),
            e("ar_warm_stone", "Warm Stone", ARCHITECTURE, LookRecipe(warmth = 0.2f, skin = 0.35f, contrast = 0.2f, blues = 0.15f, highlightColor = 0xFFE0B0, highlightAmount = 0.3f)),
            e("ar_glass_steel", "Glass & Steel", ARCHITECTURE, LookRecipe(warmth = -0.2f, blues = 0.35f, blueShift = 0.25f, contrast = 0.35f, saturation = 0.8f, rolloff = 0.4f)),
            e("ar_brutalist", "Brutalist", ARCHITECTURE, LookRecipe(saturation = 0.4f, contrast = 0.45f, crush = 0.04f, warmth = -0.05f)),
            e("ar_minimal_white", "Minimal White", ARCHITECTURE, LookRecipe(exposure = 0.25f, saturation = 0.75f, contrast = 0.15f, rolloff = 0.7f, warmth = -0.04f)),
            e("ar_heritage", "Heritage", ARCHITECTURE, LookRecipe(warmth = 0.2f, saturation = 0.78f, lift = 0.06f, contrast = 0.15f, shadowColor = 0x4A3828, shadowAmount = 0.35f)),
            e("ar_blueprint", "Blueprint", ARCHITECTURE, LookRecipe(warmth = -0.35f, saturation = 0.7f, contrast = 0.25f, shadowColor = 0x10305A, shadowAmount = 0.5f, highlightColor = 0xD8E8FF, highlightAmount = 0.3f)),
            e("ar_sunlit_facade", "Sunlit Facade", ARCHITECTURE, LookRecipe(warmth = 0.2f, contrast = 0.3f, blues = 0.35f, blueShift = -0.2f, vibrance = 0.2f, rolloff = 0.35f)),
            e("ar_interior_warm", "Interior Warm", ARCHITECTURE, LookRecipe(exposure = 0.12f, warmth = 0.18f, lift = 0.03f, contrast = 0.12f, rolloff = 0.6f, skin = 0.2f)),

            // ------------------------------------------------------------------ Black & White
            e("bw_classic", "Classic Mono", MONO, LookRecipe(mono = true, contrast = 0.2f)),
            e("bw_high_contrast", "High Contrast", MONO, LookRecipe(mono = true, contrast = 0.6f, crush = 0.04f)),
            e("bw_soft_silver", "Soft Silver", MONO, LookRecipe(mono = true, contrast = -0.1f, lift = 0.06f, rolloff = 0.4f)),
            e("bw_red_filter", "Red Filter", MONO, LookRecipe(mono = true, monoMix = floatArrayOf(0.7f, 0.25f, 0.05f), contrast = 0.35f)),
            e("bw_green_filter", "Green Filter", MONO, LookRecipe(mono = true, monoMix = floatArrayOf(0.2f, 0.7f, 0.1f), contrast = 0.2f)),
            e("bw_sepia", "Sepia", MONO, LookRecipe(mono = true, contrast = 0.15f, lift = 0.04f, shadowColor = 0x6A4A2A, shadowAmount = 0.5f, highlightColor = 0xFFE0B0, highlightAmount = 0.6f)),
            e("bw_selenium", "Selenium", MONO, LookRecipe(mono = true, contrast = 0.3f, shadowColor = 0x5A3A58, shadowAmount = 0.4f, highlightColor = 0xF0E8E0, highlightAmount = 0.2f)),
            e("bw_cyanotype", "Cyanotype", MONO, LookRecipe(mono = true, contrast = 0.2f, shadowColor = 0x0A3A70, shadowAmount = 0.8f, highlightColor = 0xC8E0FF, highlightAmount = 0.5f)),
            e("bw_matte", "Matte Mono", MONO, LookRecipe(mono = true, lift = 0.1f, contrast = 0.15f)),
            e("bw_infrared", "Infrared", MONO, LookRecipe(mono = true, monoMix = floatArrayOf(0.25f, 0.95f, -0.2f), contrast = 0.35f, rolloff = 0.3f))
        )
    }

    val all: List<Lut3D> by lazy {
        entries.map { entry ->
            Lut3D(entry.id, entry.name, SIZE, entry.category) { bake(entry.recipe) }
        }
    }

    private fun bake(recipe: LookRecipe): FloatArray {
        val table = FloatArray(SIZE * SIZE * SIZE * 3)
        val maxIdx = (SIZE - 1).toFloat()
        var idx = 0
        for (b in 0 until SIZE) {
            for (g in 0 until SIZE) {
                for (r in 0 until SIZE) {
                    val (or, og, ob) = recipe.apply(r / maxIdx, g / maxIdx, b / maxIdx)
                    table[idx++] = or
                    table[idx++] = og
                    table[idx++] = ob
                }
            }
        }
        return table
    }
}
