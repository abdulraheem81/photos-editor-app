package com.example.photoeditor3dlut.desktop

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.max

/**
 * Desktop (AWT) bridge to the platform independent [ImageEngine].
 * Lut3D, AdjustmentParams, Lut3DPresets and ImageEngine live in their own files.
 */
object DesktopLut3DProcessor {

    /**
     * Color pipeline + geometry (flip, rotate, straighten and — unless [includeCrop] is false — crop).
     */
    fun apply(
        source: BufferedImage,
        lut: Lut3D,
        adjustments: AdjustmentParams = AdjustmentParams(),
        includeCrop: Boolean = true,
        shouldContinue: () -> Boolean = { true }
    ): BufferedImage {
        val width = source.width
        val height = source.height
        val pixels = source.getRGB(0, 0, width, height, null, 0, width)
        val out = ImageEngine.process(pixels, width, height, lut, adjustments, shouldContinue)
        if (!adjustments.hasGeometry) return toImage(out, width, height)
        val frame = ImageEngine.applyGeometry(out, width, height, adjustments, includeCrop)
        return toImage(frame.pixels, frame.width, frame.height)
    }

    /** Geometry only (no color): used for the "before" image so it lines up with the edit. */
    fun geometry(source: BufferedImage, adjustments: AdjustmentParams, includeCrop: Boolean = true): BufferedImage {
        if (!adjustments.hasGeometry) return source
        val frame = ImageEngine.applyGeometry(pixelsOf(source), source.width, source.height, adjustments, includeCrop)
        return toImage(frame.pixels, frame.width, frame.height)
    }

    fun toImage(pixels: IntArray, width: Int, height: Int): BufferedImage {
        val out = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        out.setRGB(0, 0, width, height, pixels, 0, width)
        return out
    }

    fun pixelsOf(image: BufferedImage): IntArray =
        image.getRGB(0, 0, image.width, image.height, null, 0, image.width)

    fun histogram(image: BufferedImage): Histogram {
        val px = pixelsOf(image)
        return ImageEngine.histogram(px, step = if (px.size > 400_000) 2 else 1)
    }

    /** High quality downscale (progressive halving + bicubic). */
    fun scaleForPreview(source: BufferedImage, maxDimension: Int = 1600): BufferedImage {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxDimension) return toArgb(source)
        val scale = maxDimension.toDouble() / maxSide
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)

        var current = toArgb(source)
        var w = current.width
        var h = current.height
        do {
            w = if (w / 2 >= targetW) w / 2 else targetW
            h = if (h / 2 >= targetH) h / 2 else targetH
            val next = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            val g2 = next.createGraphics()
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2.drawImage(current, 0, 0, w, h, null)
            g2.dispose()
            current = next
        } while (w != targetW || h != targetH)
        return current
    }

    fun toArgb(source: BufferedImage): BufferedImage {
        if (source.type == BufferedImage.TYPE_INT_ARGB) return source
        val out = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_ARGB)
        val g2 = out.createGraphics()
        g2.drawImage(source, 0, 0, null)
        g2.dispose()
        return out
    }

    /** JPEG writers cannot handle alpha: flatten to RGB. */
    fun toRgb(source: BufferedImage): BufferedImage {
        val out = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_RGB)
        val g2 = out.createGraphics()
        g2.drawImage(source, 0, 0, java.awt.Color.BLACK, null)
        g2.dispose()
        return out
    }
}
