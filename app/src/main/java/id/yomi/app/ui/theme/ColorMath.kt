package id.yomi.app.ui.theme

import kotlin.math.abs
import kotlin.math.pow

/**
 * Matematika warna murni (tanpa Compose) agar bisa dites di JVM.
 * Warna berupa ARGB Int, sama dengan konstruktor Color(Int).
 */
object ColorMath {
    /** 0xFF000000 sebagai Int. */
    private const val OPAQUE_ALPHA = -0x1000000

    /** HSL ke ARGB. [hue] 0..360, [saturation] dan [lightness] 0..1. */
    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val chroma = (1f - abs(2f * l - 1f)) * s
        val x = chroma * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - chroma / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(chroma, x, 0f)
            h < 120f -> Triple(x, chroma, 0f)
            h < 180f -> Triple(0f, chroma, x)
            h < 240f -> Triple(0f, x, chroma)
            h < 300f -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        return OPAQUE_ALPHA or
            (channel(r + m) shl 16) or
            (channel(g + m) shl 8) or
            channel(b + m)
    }

    private fun channel(value: Float): Int = (value * 255f + 0.5f).toInt().coerceIn(0, 255)

    /** Luminans relatif menurut WCAG 2.x (0 = hitam, 1 = putih). */
    fun relativeLuminance(argb: Int): Double {
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linear(channel: Int): Double {
        val v = channel / 255.0
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    /** Rasio kontras WCAG antara dua warna, 1.0 sampai 21.0. */
    fun contrastRatio(first: Int, second: Int): Double {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
