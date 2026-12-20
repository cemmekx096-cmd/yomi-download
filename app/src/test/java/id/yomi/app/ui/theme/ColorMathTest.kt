package id.yomi.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {

    @Test
    fun hslToArgb_warnaPokok() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.hslToArgb(0f, 1f, 0.5f))
        assertEquals(0xFF00FF00.toInt(), ColorMath.hslToArgb(120f, 1f, 0.5f))
        assertEquals(0xFF0000FF.toInt(), ColorMath.hslToArgb(240f, 1f, 0.5f))
    }

    @Test
    fun hslToArgb_hitamPutihDanAbu() {
        assertEquals(0xFF000000.toInt(), ColorMath.hslToArgb(0f, 0f, 0f))
        assertEquals(0xFFFFFFFF.toInt(), ColorMath.hslToArgb(0f, 0f, 1f))
        assertEquals(0xFF808080.toInt(), ColorMath.hslToArgb(200f, 0f, 0.5f))
    }

    @Test
    fun hslToArgb_hueDinormalkan() {
        assertEquals(ColorMath.hslToArgb(30f, 0.8f, 0.4f), ColorMath.hslToArgb(390f, 0.8f, 0.4f))
        assertEquals(ColorMath.hslToArgb(330f, 0.8f, 0.4f), ColorMath.hslToArgb(-30f, 0.8f, 0.4f))
    }

    @Test
    fun contrastRatio_hitamTerhadapPutihDua21() {
        val ratio = ColorMath.contrastRatio(0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        assertEquals(21.0, ratio, 0.01)
    }

    @Test
    fun contrastRatio_simetrisDanSatuUntukWarnaSama() {
        val a = 0xFF3D6BFF.toInt()
        val b = 0xFFF0F0F0.toInt()
        assertEquals(ColorMath.contrastRatio(a, b), ColorMath.contrastRatio(b, a), 1e-9)
        assertEquals(1.0, ColorMath.contrastRatio(a, a), 1e-9)
        assertTrue(ColorMath.contrastRatio(a, b) > 1.0)
    }
}
