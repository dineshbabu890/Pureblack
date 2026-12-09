package com.dinesh.pureblack.color

import android.graphics.Color
import com.dinesh.pureblack.model.ResolvedAppConfig
import kotlin.math.pow

/**
 * Smart color filter that remaps opaque, low-saturation dark grays (such as Material
 * #121212, #17171A, #1C1B1F, #202124) to pure AMOLED #000000 while leaving:
 *  - translucent scrims/ripples untouched (alpha < 235)
 *  - colorful accents/buttons untouched (HSV saturation > saturationCap)
 *  - light text/icons/surfaces untouched (WCAG relative luminance > luminanceThreshold)
 */
object DarkSurfaceFilter {

    const val PURE_BLACK: Int = 0xFF000000.toInt()
    const val HAIRLINE_COLOR: Int = 0xFF1F1F23.toInt()
    private const val MIN_OPAQUE_ALPHA = 235

    fun shouldCrushToBlack(color: Int, config: ResolvedAppConfig): Boolean {
        if (!config.isEnabled) return false
        if (color == PURE_BLACK) return false

        val alpha = Color.alpha(color)
        if (alpha < MIN_OPAQUE_ALPHA) return false

        val saturation = computeHsvSaturation(color)
        if (saturation > config.saturationCap) return false

        val luminance = computeRelativeLuminance(color)
        return luminance <= config.luminanceThreshold
    }

    fun computeRelativeLuminance(color: Int): Float {
        val r = linearizeChannel(Color.red(color) / 255.0)
        val g = linearizeChannel(Color.green(color) / 255.0)
        val b = linearizeChannel(Color.blue(color) / 255.0)
        return (0.2126 * r + 0.7152 * g + 0.0722 * b).toFloat()
    }

    fun computeHsvSaturation(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        if (max == 0f) return 0f
        return (max - min) / max
    }

    private fun linearizeChannel(channel: Double): Double {
        return if (channel <= 0.04045) {
            channel / 12.92
        } else {
            ((channel + 0.055) / 1.055).pow(2.4)
        }
    }
}
