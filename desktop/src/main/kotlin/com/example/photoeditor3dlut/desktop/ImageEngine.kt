package com.example.photoeditor3dlut.desktop

import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** RGB + luma histogram (256 bins each). */
class Histogram(
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray,
    val luma: IntArray
) {
    /** Robust peak (ignores the clipped end bins so they do not flatten the graph). */
    val peak: Int = run {
        var m = 1
        for (i in 2..253) {
            m = max(m, max(max(red[i], green[i]), max(blue[i], luma[i])))
        }
        m
    }
}

/**
 * Platform independent, multi-threaded photo pipeline working on packed ARGB ints.
 *
 * Order of operations:
 *  1. lens: chromatic aberration (sampling)
 *  2. tone: exposure, white balance, contrast, highlights / shadows, clarity
 *  3. color: saturation, vibrance
 *  4. look: 3D LUT (trilinear) blended by intensity, matte fade
 *  5. light: bloom, film halation, light leak
 *  6. lens & film: vignette, grain
 */
object ImageEngine {

    private const val LOW_RES_TARGET = 320

    fun process(
        src: IntArray,
        width: Int,
        height: Int,
        lut: Lut3D,
        adj: AdjustmentParams,
        shouldContinue: () -> Boolean = { true }
    ): IntArray {
        val n = width * height
        require(width > 0 && height > 0 && src.size >= n) { "Bad image size" }
        val dst = IntArray(n)
        val grader = Grader(lut, adj)

        val needsGlow = adj.bloom > 0.001f || adj.halation > 0.001f
        val needsClarity = abs(adj.clarity) > 0.001f
        val needsHaze = abs(adj.dehaze) > 0.001f
        val low = if (needsGlow || needsClarity || needsHaze) {
            buildLowRes(src, width, height, grader, needsGlow, needsClarity, needsHaze)
        } else null
        val sharpen = adj.sharpen.coerceIn(0f, 1f) * 2.2f

        val maxDim = max(width, height)
        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val invCx = 1f / max(cx, 1f)
        val invCy = 1f / max(cy, 1f)
        val invW = 1f / width
        val invH = 1f / height

        val chroma = adj.chromatic.coerceIn(0f, 1f) * maxDim * 0.006f
        val useChroma = chroma >= 0.5f
        val bloomK = adj.bloom.coerceIn(0f, 1f) * 1.5f
        val halK = adj.halation.coerceIn(0f, 1f) * 1.6f
        val leak = adj.lightLeak.coerceIn(0f, 1f)
        val vig = adj.vignette.coerceIn(-1f, 1f)
        val grain = adj.grain.coerceIn(0f, 1f) * 0.16f
        val grainCell = max(1, maxDim / 1400)
        val fade = adj.fade.coerceIn(0f, 1f)

        val bands = min(height, Runtime.getRuntime().availableProcessors() * 4).coerceAtLeast(1)
        val rowsPerBand = (height + bands - 1) / bands
        val cancelled = AtomicBoolean(false)

        IntStream.range(0, bands).parallel().forEach { band ->
            val c = FloatArray(3)
            val g3 = FloatArray(3)
            val yStart = band * rowsPerBand
            val yEnd = min(height, yStart + rowsPerBand)
            var y = yStart
            while (y < yEnd) {
                if (cancelled.get()) return@forEach
                if ((y and 15) == 0 && !shouldContinue()) {
                    cancelled.set(true)
                    return@forEach
                }
                val ny = (y - cy) * invCy
                val v = y * invH
                val rowOff = y * width
                for (x in 0 until width) {
                    val i = rowOff + x
                    val px = src[i]
                    val a = px ushr 24
                    if (useChroma) {
                        val nx = (x - cx) * invCx
                        val dx = (nx * chroma).toInt()
                        val dy = (ny * chroma).toInt()
                        val xr = (x + dx).coerceIn(0, width - 1)
                        val yr = (y + dy).coerceIn(0, height - 1)
                        val xb = (x - dx).coerceIn(0, width - 1)
                        val yb = (y - dy).coerceIn(0, height - 1)
                        c[0] = ((src[yr * width + xr] ushr 16) and 0xFF) * INV255
                        c[1] = ((px ushr 8) and 0xFF) * INV255
                        c[2] = (src[yb * width + xb] and 0xFF) * INV255
                    } else {
                        c[0] = ((px ushr 16) and 0xFF) * INV255
                        c[1] = ((px ushr 8) and 0xFF) * INV255
                        c[2] = (px and 0xFF) * INV255
                    }

                    var detail = 0f
                    if (low != null && low.blurLuma != null) {
                        val l = luma(c[0], c[1], c[2])
                        detail = l - low.sample1(low.blurLuma, x, y)
                    }
                    var fine = 0f
                    if (sharpen > 0f) {
                        val xl = if (x > 0) src[i - 1] else px
                        val xr = if (x < width - 1) src[i + 1] else px
                        val yu = if (y > 0) src[i - width] else px
                        val yd = if (y < height - 1) src[i + width] else px
                        val around = (lumaOf(xl) + lumaOf(xr) + lumaOf(yu) + lumaOf(yd)) * 0.25f
                        fine = (lumaOf(px) - around) * sharpen
                    }
                    val haze = if (low != null && low.haze != null) low.sample1(low.haze, x, y) else 0f
                    grader.grade(c, detail, fine, haze)

                    var r = c[0]
                    var g = c[1]
                    var b = c[2]

                    if (fade > 0f) {
                        r = r * (1f - fade * 0.20f) + fade * 0.105f
                        g = g * (1f - fade * 0.20f) + fade * 0.100f
                        b = b * (1f - fade * 0.20f) + fade * 0.115f
                    }

                    // ---- Light: bloom & halation (screen blend)
                    if (low != null && low.glow != null) {
                        low.sample3(low.glow, x, y, g3)
                        if (bloomK > 0f) {
                            r = screen(r, g3[0] * bloomK)
                            g = screen(g, g3[1] * bloomK)
                            b = screen(b, g3[2] * bloomK)
                        }
                        if (halK > 0f) {
                            val h = luma(g3[0], g3[1], g3[2]) * halK
                            r = screen(r, h)
                            g = screen(g, h * 0.30f)
                            b = screen(b, h * 0.10f)
                        }
                    }

                    // ---- Light: analog light leak
                    if (leak > 0f) {
                        val u = x * invW
                        val d1u = u + 0.05f
                        val d1v = v - 0.30f
                        val l1 = exp(-(d1u * d1u * 1.0f + d1v * d1v * 0.55f) * 9f) * leak
                        val d2u = u - 1.05f
                        val d2v = v - 0.78f
                        val l2 = exp(-(d2u * d2u * 1.0f + d2v * d2v * 0.7f) * 14f) * leak * 0.8f
                        r = screen(r, l1 * 1.00f + l2 * 1.00f)
                        g = screen(g, l1 * 0.50f + l2 * 0.22f)
                        b = screen(b, l1 * 0.16f + l2 * 0.52f)
                    }

                    // ---- Lens: vignette
                    if (vig != 0f) {
                        val nx = (x - cx) * invCx
                        val d = (nx * nx + ny * ny) * 0.5f
                        val w = smoothstep(0.18f, 1.05f, d) * abs(vig) * 0.85f
                        if (vig > 0f) {
                            val k = 1f - w
                            r *= k; g *= k; b *= k
                        } else {
                            r += (1f - r) * w; g += (1f - g) * w; b += (1f - b) * w
                        }
                    }

                    // ---- Film grain (monochrome, strongest in mid-tones)
                    if (grain > 0f) {
                        val l = luma(r, g, b).coerceIn(0f, 1f)
                        val amp = grain * (0.35f + 2.6f * l * (1f - l))
                        val nse = hash(x / grainCell, y / grainCell) * amp
                        r += nse; g += nse; b += nse
                    }

                    val ro = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                    val go = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                    val bo = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                    dst[i] = (a shl 24) or (ro shl 16) or (go shl 8) or bo
                }
                y++
            }
        }
        if (cancelled.get()) throw CancellationException("Processing cancelled")
        return dst
    }

    fun histogram(pixels: IntArray, step: Int = 1): Histogram {
        val r = IntArray(256)
        val g = IntArray(256)
        val b = IntArray(256)
        val l = IntArray(256)
        var i = 0
        val s = step.coerceAtLeast(1)
        while (i < pixels.size) {
            val p = pixels[i]
            val pr = (p ushr 16) and 0xFF
            val pg = (p ushr 8) and 0xFF
            val pb = p and 0xFF
            r[pr]++; g[pg]++; b[pb]++
            l[((pr * 54 + pg * 183 + pb * 19) shr 8).coerceIn(0, 255)]++
            i += s
        }
        return Histogram(r, g, b, l)
    }

    /** A small synthetic sunset landscape, used to preview looks before a photo is opened. */
    fun sampleScene(width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        val sunX = 0.68f
        val sunY = 0.46f
        val horizon = 0.62f
        for (y in 0 until height) {
            val v = y / (height - 1f)
            for (x in 0 until width) {
                val u = x / (width - 1f)
                var r: Float
                var g: Float
                var b: Float
                val ridge = 0.50f + 0.06f * sin(u * 9f) + 0.035f * sin(u * 23f + 1.3f)
                val ridge2 = 0.56f + 0.04f * sin(u * 6f + 2.1f) + 0.02f * sin(u * 31f)
                if (v < horizon) {
                    val t = v / horizon
                    r = mixf(0.10f, 1.00f, t.pow(1.6f))
                    g = mixf(0.16f, 0.55f, t.pow(1.8f))
                    b = mixf(0.42f, 0.38f, t)
                    val du = (u - sunX) * (width.toFloat() / height)
                    val dv = v - sunY
                    val d = sqrt(du * du + dv * dv)
                    val glow = exp(-d * 7f) * 0.9f
                    r += glow; g += glow * 0.75f; b += glow * 0.35f
                    if (d < 0.07f) { r = 1f; g = 0.95f; b = 0.80f }
                    if (v > ridge) { r = 0.22f + 0.1f * t; g = 0.12f + 0.05f * t; b = 0.24f }
                    if (v > ridge2) { r = 0.10f; g = 0.07f; b = 0.16f }
                } else {
                    val t = (v - horizon) / (1f - horizon)
                    val mv = horizon - (v - horizon) * 0.8f
                    val sky = mixf(0.10f, 1.00f, (mv / horizon).coerceIn(0f, 1f).pow(1.6f))
                    val wave = 0.04f * sin(v * 180f + u * 6f)
                    r = sky * 0.75f * (1f - t * 0.6f) + wave
                    g = sky * 0.42f * (1f - t * 0.5f) + 0.05f + wave
                    b = 0.30f + 0.12f * (1f - t) + wave
                    val du = u - sunX
                    val streak = exp(-du * du * 140f) * (1f - t) * 0.7f
                    r += streak; g += streak * 0.7f; b += streak * 0.3f
                }
                val ro = (r.coerceIn(0f, 1f) * 255f).toInt()
                val go = (g.coerceIn(0f, 1f) * 255f).toInt()
                val bo = (b.coerceIn(0f, 1f) * 255f).toInt()
                out[y * width + x] = (0xFF shl 24) or (ro shl 16) or (go shl 8) or bo
            }
        }
        return out
    }

    // ------------------------------------------------------------------ geometry

    /** Result of a crop / rotate / straighten pass. */
    class Frame(val pixels: IntArray, val width: Int, val height: Int)

    /** Size of the image after flips and 90° rotations (before straighten and crop). */
    fun orientedSize(width: Int, height: Int, rotation: Int): Pair<Int, Int> =
        if (((rotation % 4) + 4) % 4 % 2 == 1) height to width else width to height

    /**
     * Effective crop rectangle in oriented-frame pixels [left, top, right, bottom].
     * With [AdjustmentParams.cropAspect] set, the rectangle is trimmed around its center so every
     * photo (also in batch mode, whatever its shape) gets exactly that aspect ratio.
     */
    fun cropRect(frameW: Int, frameH: Int, adj: AdjustmentParams): FloatArray {
        var l = adj.cropLeft.coerceIn(0f, 1f) * frameW
        var t = adj.cropTop.coerceIn(0f, 1f) * frameH
        var r = adj.cropRight.coerceIn(0f, 1f) * frameW
        var b = adj.cropBottom.coerceIn(0f, 1f) * frameH
        if (r - l < 1f) { l = 0f; r = frameW.toFloat() }
        if (b - t < 1f) { t = 0f; b = frameH.toFloat() }
        val a = adj.cropAspect
        if (a > 0f) {
            val w = r - l
            val h = b - t
            if (w / h > a) {
                val nw = h * a
                val cx = (l + r) / 2f
                l = cx - nw / 2f; r = cx + nw / 2f
            } else {
                val nh = w / a
                val cy = (t + b) / 2f
                t = cy - nh / 2f; b = cy + nh / 2f
            }
        }
        return floatArrayOf(l, t, r, b)
    }

    /**
     * Applies flips, 90° rotation, straighten (with automatic zoom so no empty corners show) and,
     * when [includeCrop] is true, the crop. Bilinear resampling, multi-threaded.
     */
    fun applyGeometry(
        src: IntArray,
        width: Int,
        height: Int,
        adj: AdjustmentParams,
        includeCrop: Boolean = true
    ): Frame {
        val rot = ((adj.rotation % 4) + 4) % 4
        val (fw, fh) = orientedSize(width, height, rot)
        val theta = Math.toRadians(adj.straighten.coerceIn(-45f, 45f).toDouble())
        val ct = cos(theta).toFloat()
        val st = sin(theta).toFloat()
        val ac = abs(ct)
        val asn = abs(st)
        val scale = if (adj.straighten == 0f) 1f else max((fw * ac + fh * asn) / fw, (fw * asn + fh * ac) / fh)
        val rect = if (includeCrop) cropRect(fw, fh, adj) else floatArrayOf(0f, 0f, fw.toFloat(), fh.toFloat())

        val identity = rot == 0 && !adj.flipH && !adj.flipV && adj.straighten == 0f &&
            rect[0] <= 0f && rect[1] <= 0f && rect[2] >= fw && rect[3] >= fh
        if (identity) return Frame(src, width, height)

        val ow = max(1, (rect[2] - rect[0]).roundToInt())
        val oh = max(1, (rect[3] - rect[1]).roundToInt())
        val sx = (rect[2] - rect[0]) / ow
        val sy = (rect[3] - rect[1]) / oh
        val out = IntArray(ow * oh)
        val cx = fw / 2f
        val cy = fh / 2f
        val invScale = 1f / scale
        val bands = min(oh, Runtime.getRuntime().availableProcessors() * 4).coerceAtLeast(1)
        val rows = (oh + bands - 1) / bands

        IntStream.range(0, bands).parallel().forEach { band ->
            val y0 = band * rows
            val y1 = min(oh, y0 + rows)
            for (oy in y0 until y1) {
                val fy = rect[1] + (oy + 0.5f) * sy
                for (ox in 0 until ow) {
                    val fx = rect[0] + (ox + 0.5f) * sx
                    // undo straighten (rotate back around the frame center, undo auto-zoom)
                    val dx = fx - cx
                    val dy = fy - cy
                    val ux = (dx * ct + dy * st) * invScale + cx
                    val uy = (-dx * st + dy * ct) * invScale + cy
                    // undo 90° rotations (clockwise quarter turns)
                    var px: Float
                    var py: Float
                    when (rot) {
                        1 -> { px = uy; py = height - ux }
                        2 -> { px = width - ux; py = height - uy }
                        3 -> { px = width - uy; py = ux }
                        else -> { px = ux; py = uy }
                    }
                    if (adj.flipH) px = width - px
                    if (adj.flipV) py = height - py
                    out[oy * ow + ox] = bilinear(src, width, height, px - 0.5f, py - 0.5f)
                }
            }
        }
        return Frame(out, ow, oh)
    }

    private fun bilinear(src: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val xc = x.coerceIn(0f, (w - 1).toFloat())
        val yc = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = xc.toInt()
        val y0 = yc.toInt()
        val x1 = min(x0 + 1, w - 1)
        val y1 = min(y0 + 1, h - 1)
        val tx = xc - x0
        val ty = yc - y0
        val p00 = src[y0 * w + x0]
        val p10 = src[y0 * w + x1]
        val p01 = src[y1 * w + x0]
        val p11 = src[y1 * w + x1]
        var result = 0
        var shift = 0
        while (shift <= 24) {
            val a = ((p00 ushr shift) and 0xFF) + (((p10 ushr shift) and 0xFF) - ((p00 ushr shift) and 0xFF)) * tx
            val b = ((p01 ushr shift) and 0xFF) + (((p11 ushr shift) and 0xFF) - ((p01 ushr shift) and 0xFF)) * tx
            val v = (a + (b - a) * ty + 0.5f).toInt().coerceIn(0, 255)
            result = result or (v shl shift)
            shift += 8
        }
        return result
    }

    // ------------------------------------------------------------------ internals

    private const val INV255 = 1f / 255f

    private fun luma(r: Float, g: Float, b: Float) = 0.2126f * r + 0.7152f * g + 0.0722f * b
    private fun lumaOf(p: Int): Float =
        (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) * INV255
    private fun mixf(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun screen(base: Float, light: Float): Float {
        val l = light.coerceIn(0f, 1f)
        return 1f - (1f - base) * (1f - l)
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Deterministic hash noise in [-0.5, 0.5]. */
    private fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65535f - 0.5f
    }

    /** Pre-computed color pipeline: tone, color and 3D LUT. Thread-safe. */
    private class Grader(lut: Lut3D, adj: AdjustmentParams) {
        private val expMul = 2f.pow(adj.exposure)
        private val warmth = adj.warmth
        private val tint = adj.tint
        private val contrast = adj.contrast
        private val highlights = adj.highlights
        private val shadows = adj.shadows
        private val clarity = adj.clarity
        private val saturation = adj.saturation
        private val vibrance = adj.vibrance
        private val intensity = adj.intensity.coerceIn(0f, 1f)
        private val useLut = intensity > 0f && lut.id != "original"
        private val table = lut.table
        private val size = lut.size
        private val maxIdx = lut.size - 1
        private val strideG = lut.size * 3
        private val strideB = lut.size * lut.size * 3
        private val whites = adj.whites
        private val blacks = adj.blacks
        private val dehaze = adj.dehaze.coerceIn(-1f, 1f)
        private val splitShadow = hueColor(adj.splitShadowHue)
        private val splitHighlight = hueColor(adj.splitHighlightHue)
        private val splitShadowAmt = adj.splitShadowAmount.coerceIn(0f, 1f)
        private val splitHighlightAmt = adj.splitHighlightAmount.coerceIn(0f, 1f)

        fun grade(c: FloatArray, detail: Float, fine: Float = 0f, haze: Float = 0f) {
            var r = c[0] * expMul
            var g = c[1] * expMul
            var b = c[2] * expMul

            if (dehaze > 0f) {
                // Remove the estimated airlight veil, then restore some color.
                val k = (haze * dehaze * 0.7f).coerceIn(0f, 0.6f)
                val inv = 1f / (1f - k)
                r = (r - k) * inv + k * 0.25f
                g = (g - k) * inv + k * 0.25f
                b = (b - k) * inv + k * 0.25f
                val l = luma(r, g, b)
                val sat = 1f + dehaze * 0.25f
                r = l + (r - l) * sat; g = l + (g - l) * sat; b = l + (b - l) * sat
            } else if (dehaze < 0f) {
                val k = -dehaze * 0.45f
                r += (0.82f - r) * k; g += (0.84f - g) * k; b += (0.87f - b) * k
            }

            if (warmth != 0f || tint != 0f) {
                r += warmth * 0.10f + tint * 0.035f
                g -= tint * 0.07f
                b += -warmth * 0.10f + tint * 0.035f
            }
            if (contrast != 1f) {
                r = (r - 0.5f) * contrast + 0.5f
                g = (g - 0.5f) * contrast + 0.5f
                b = (b - 0.5f) * contrast + 0.5f
            }
            if (highlights != 0f || shadows != 0f || clarity != 0f || whites != 0f || blacks != 0f || fine != 0f) {
                val l = luma(r, g, b).coerceIn(0f, 1f)
                val sw = (1f - l) * (1f - l)
                val hw = l * l
                var d = shadows * 0.32f * sw + highlights * 0.32f * hw
                if (whites != 0f) d += whites * 0.22f * hw * hw
                if (blacks != 0f) d += blacks * 0.22f * sw * sw
                if (clarity != 0f) d += detail * clarity * 1.4f * (0.25f + 3f * l * (1f - l))
                d += fine
                r += d; g += d; b += d
            }
            if (saturation != 1f) {
                val l = luma(r, g, b)
                r = l + (r - l) * saturation
                g = l + (g - l) * saturation
                b = l + (b - l) * saturation
            }
            if (vibrance != 0f) {
                val mx = max(r, max(g, b))
                val mn = min(r, min(g, b))
                val s = (mx - mn).coerceIn(0f, 1f)
                val k = (1f + vibrance * (1f - s) * 1.2f).coerceAtLeast(0f)
                val l = luma(r, g, b)
                r = l + (r - l) * k
                g = l + (g - l) * k
                b = l + (b - l) * k
            }

            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)

            if (useLut) {
                val rf = r * maxIdx
                val gf = g * maxIdx
                val bf = b * maxIdx
                val r0 = min(rf.toInt(), maxIdx - 1)
                val g0 = min(gf.toInt(), maxIdx - 1)
                val b0 = min(bf.toInt(), maxIdx - 1)
                val dr = rf - r0
                val dg = gf - g0
                val db = bf - b0
                val base = (r0 + g0 * size + b0 * size * size) * 3
                val t = table
                for (ch in 0..2) {
                    val i000 = base + ch
                    val c00 = t[i000] + (t[i000 + 3] - t[i000]) * dr
                    val c10 = t[i000 + strideG] + (t[i000 + strideG + 3] - t[i000 + strideG]) * dr
                    val c01 = t[i000 + strideB] + (t[i000 + strideB + 3] - t[i000 + strideB]) * dr
                    val c11 = t[i000 + strideB + strideG] +
                        (t[i000 + strideB + strideG + 3] - t[i000 + strideB + strideG]) * dr
                    val c0 = c00 + (c10 - c00) * dg
                    val c1 = c01 + (c11 - c01) * dg
                    val out = c0 + (c1 - c0) * db
                    when (ch) {
                        0 -> c[0] = r + (out - r) * intensity
                        1 -> c[1] = g + (out - g) * intensity
                        else -> c[2] = b + (out - b) * intensity
                    }
                }
            } else {
                c[0] = r; c[1] = g; c[2] = b
            }

            if (splitShadowAmt > 0f || splitHighlightAmt > 0f) {
                val l = luma(c[0], c[1], c[2]).coerceIn(0f, 1f)
                val sw = (1f - l) * (1f - l) * splitShadowAmt * 0.5f
                val hw = l * l * splitHighlightAmt * 0.4f
                for (k in 0..2) {
                    c[k] = (c[k] + (splitShadow[k] - 0.5f) * sw + (splitHighlight[k] - 0.5f) * hw).coerceIn(0f, 1f)
                }
            }
        }
    }

    /** Fully saturated color for a hue in degrees. */
    private fun hueColor(hue: Float): FloatArray {
        val h = ((hue % 360f) + 360f) % 360f / 60f
        val x = 1f - abs(h % 2f - 1f)
        return when (h.toInt()) {
            0 -> floatArrayOf(1f, x, 0f)
            1 -> floatArrayOf(x, 1f, 0f)
            2 -> floatArrayOf(0f, 1f, x)
            3 -> floatArrayOf(0f, x, 1f)
            4 -> floatArrayOf(x, 0f, 1f)
            else -> floatArrayOf(1f, 0f, x)
        }
    }

    /** Low resolution helper maps, bilinearly sampled at full resolution. */
    private class LowRes(
        val lw: Int,
        val lh: Int,
        private val scaleX: Float,
        private val scaleY: Float,
        val glow: FloatArray?,
        val blurLuma: FloatArray?,
        val haze: FloatArray? = null
    ) {
        fun sample1(map: FloatArray, x: Int, y: Int): Float {
            val fx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, (lw - 1).toFloat())
            val fy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, (lh - 1).toFloat())
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val x1 = min(x0 + 1, lw - 1)
            val y1 = min(y0 + 1, lh - 1)
            val tx = fx - x0
            val ty = fy - y0
            val a = map[y0 * lw + x0] + (map[y0 * lw + x1] - map[y0 * lw + x0]) * tx
            val b = map[y1 * lw + x0] + (map[y1 * lw + x1] - map[y1 * lw + x0]) * tx
            return a + (b - a) * ty
        }

        fun sample3(map: FloatArray, x: Int, y: Int, out: FloatArray) {
            val fx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, (lw - 1).toFloat())
            val fy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, (lh - 1).toFloat())
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val x1 = min(x0 + 1, lw - 1)
            val y1 = min(y0 + 1, lh - 1)
            val tx = fx - x0
            val ty = fy - y0
            val i00 = (y0 * lw + x0) * 3
            val i10 = (y0 * lw + x1) * 3
            val i01 = (y1 * lw + x0) * 3
            val i11 = (y1 * lw + x1) * 3
            for (k in 0..2) {
                val a = map[i00 + k] + (map[i10 + k] - map[i00 + k]) * tx
                val b = map[i01 + k] + (map[i11 + k] - map[i01 + k]) * tx
                out[k] = a + (b - a) * ty
            }
        }
    }

    private fun buildLowRes(
        src: IntArray,
        width: Int,
        height: Int,
        grader: Grader,
        glow: Boolean,
        clarity: Boolean,
        haze: Boolean = false
    ): LowRes {
        val f = max(1, ceil(max(width, height) / LOW_RES_TARGET.toFloat()).toInt())
        val lw = (width + f - 1) / f
        val lh = (height + f - 1) / f
        val sums = FloatArray(lw * lh * 3)
        val counts = IntArray(lw * lh)
        for (y in 0 until height) {
            val ly = y / f
            val row = y * width
            for (x in 0 until width) {
                val p = src[row + x]
                val li = ly * lw + x / f
                sums[li * 3] += ((p ushr 16) and 0xFF) * INV255
                sums[li * 3 + 1] += ((p ushr 8) and 0xFF) * INV255
                sums[li * 3 + 2] += (p and 0xFF) * INV255
                counts[li]++
            }
        }
        for (i in 0 until lw * lh) {
            val inv = 1f / max(1, counts[i])
            sums[i * 3] *= inv
            sums[i * 3 + 1] *= inv
            sums[i * 3 + 2] *= inv
        }

        var blurLuma: FloatArray? = null
        if (clarity) {
            val l = FloatArray(lw * lh)
            for (i in l.indices) l[i] = luma(sums[i * 3], sums[i * 3 + 1], sums[i * 3 + 2])
            boxBlur(l, lw, lh, 1, max(1, (max(lw, lh) * 0.025f).toInt()), 3)
            blurLuma = l
        }

        var glowMap: FloatArray? = null
        if (glow) {
            val gm = FloatArray(lw * lh * 3)
            val c = FloatArray(3)
            for (i in 0 until lw * lh) {
                c[0] = sums[i * 3]; c[1] = sums[i * 3 + 1]; c[2] = sums[i * 3 + 2]
                grader.grade(c, 0f)
                val w = smoothstep(0.55f, 1.0f, luma(c[0], c[1], c[2]))
                gm[i * 3] = c[0] * w
                gm[i * 3 + 1] = c[1] * w
                gm[i * 3 + 2] = c[2] * w
            }
            boxBlur(gm, lw, lh, 3, max(1, (max(lw, lh) * 0.035f).toInt()), 3)
            glowMap = gm
        }

        var hazeMap: FloatArray? = null
        if (haze) {
            // Dark-channel style airlight estimate: blurred minimum of R, G, B.
            val hm = FloatArray(lw * lh)
            for (i in hm.indices) hm[i] = min(sums[i * 3], min(sums[i * 3 + 1], sums[i * 3 + 2]))
            boxBlur(hm, lw, lh, 1, max(1, (max(lw, lh) * 0.06f).toInt()), 3)
            hazeMap = hm
        }

        return LowRes(lw, lh, lw / width.toFloat(), lh / height.toFloat(), glowMap, blurLuma, hazeMap)
    }

    /** Separable box blur, [passes] times (≈ gaussian), on interleaved [ch]-channel data. */
    private fun boxBlur(data: FloatArray, w: Int, h: Int, ch: Int, radius: Int, passes: Int) {
        if (radius < 1) return
        val tmp = FloatArray(data.size)
        val norm = 1f / (2 * radius + 1)
        repeat(passes) {
            for (y in 0 until h) {
                val row = y * w
                for (k in 0 until ch) {
                    var sum = 0f
                    for (i in -radius..radius) sum += data[(row + i.coerceIn(0, w - 1)) * ch + k]
                    for (x in 0 until w) {
                        tmp[(row + x) * ch + k] = sum * norm
                        val add = min(x + radius + 1, w - 1)
                        val rem = max(x - radius, 0)
                        sum += data[(row + add) * ch + k] - data[(row + rem) * ch + k]
                    }
                }
            }
            for (x in 0 until w) {
                for (k in 0 until ch) {
                    var sum = 0f
                    for (i in -radius..radius) sum += tmp[(i.coerceIn(0, h - 1) * w + x) * ch + k]
                    for (y in 0 until h) {
                        data[(y * w + x) * ch + k] = sum * norm
                        val add = min(y + radius + 1, h - 1)
                        val rem = max(y - radius, 0)
                        sum += tmp[(add * w + x) * ch + k] - tmp[(rem * w + x) * ch + k]
                    }
                }
            }
        }
    }
}
