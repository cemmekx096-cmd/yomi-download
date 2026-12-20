// path: app/src/test/java/id/yomi/app/ui/theme/YomiColorSchemesTest.kt
package id.yomi.app.ui.theme

import androidx.compose.ui.graphics.Color
import id.yomi.app.contract.ColorSchemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YomiColorSchemesTest {

    private val schemes = ColorSchemeId.entries.filter { it != ColorSchemeId.DYNAMIC }

    @Test
    fun semuaSkemaNonDinamisPunyaWarnaTerangDanGelap() {
        for (id in schemes) {
            for (dark in listOf(false, true)) {
                assertNotNull("$id dark=$dark", YomiColorSchemes.colorSchemeFor(id, dark, pureBlack = false))
            }
        }
    }

    @Test
    fun dinamisTidakPunyaPaletSendiriDanJatuhKeYomiBilaDipaksa() {
        assertNull(YomiColorSchemes.colorSchemeFor(ColorSchemeId.DYNAMIC, dark = false, pureBlack = false))
        val fallback = YomiColorSchemes.staticColorScheme(ColorSchemeId.DYNAMIC, dark = true, pureBlack = false)
        val yomi = YomiColorSchemes.staticColorScheme(ColorSchemeId.YOMI, dark = true, pureBlack = false)
        assertEquals(yomi.primary, fallback.primary)
    }

    @Test
    fun hitamPekat_latarHitamUntukSemuaSkema() {
        for (id in schemes) {
            val colors = YomiColorSchemes.colorSchemeFor(id, dark = true, pureBlack = true)!!
            assertEquals("$id background", Color.Black, colors.background)
            assertEquals("$id surface", Color.Black, colors.surface)
        }
    }

    @Test
    fun hitamPekat_tidakBerlakuDiModeTerang() {
        for (id in schemes) {
            val normal = YomiColorSchemes.colorSchemeFor(id, dark = false, pureBlack = false)!!
            val flagged = YomiColorSchemes.colorSchemeFor(id, dark = false, pureBlack = true)!!
            assertEquals("$id", normal.background, flagged.background)
        }
    }

    @Test
    fun terangDanGelapBerbeda() {
        for (id in schemes) {
            val light = YomiColorSchemes.colorSchemeFor(id, dark = false, pureBlack = false)!!
            val dark = YomiColorSchemes.colorSchemeFor(id, dark = true, pureBlack = false)!!
            assertNotEquals("$id", light.background, dark.background)
        }
    }

    @Test
    fun setiapSkemaPunyaCiriWarnaSendiri() {
        val signatures = schemes.map { id ->
            val light = YomiColorSchemes.colorSchemeFor(id, dark = false, pureBlack = false)!!
            val dark = YomiColorSchemes.colorSchemeFor(id, dark = true, pureBlack = false)!!
            listOf(light.background.value, dark.background.value, light.primary.value, dark.primary.value)
        }
        assertEquals(schemes.size, signatures.toSet().size)
    }

    @Test
    fun paletTanpaWadah_wadahTurunanTidakSamaDenganPermukaan() {
        val derived = listOf(
            ColorSchemeId.COTTONCANDY,
            ColorSchemeId.CLOUDFLARE,
            ColorSchemeId.DOOM,
            ColorSchemeId.MATRIX,
            ColorSchemeId.MOCHA,
            ColorSchemeId.SAPPHIRE,
        )
        for (id in derived) {
            for (dark in listOf(false, true)) {
                val colors = YomiColorSchemes.colorSchemeFor(id, dark, pureBlack = false)!!
                assertNotEquals("$id dark=$dark", colors.surface, colors.surfaceContainerHigh)
                assertNotEquals("$id dark=$dark", colors.surfaceContainerLowest, colors.surfaceContainerHighest)
            }
        }
    }

    @Test
    fun namaTampilanTidakKosongDanUnik() {
        val names = ColorSchemeId.entries.map { YomiColorSchemes.displayName(it) }
        assertTrue(names.none { it.isBlank() })
        assertEquals(ColorSchemeId.entries.size, names.toSet().size)
    }
}
