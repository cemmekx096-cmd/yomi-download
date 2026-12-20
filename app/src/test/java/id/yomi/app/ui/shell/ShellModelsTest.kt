package id.yomi.app.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellModelsTest {

    @Test
    fun badgeText_angkaBiasa() {
        assertEquals("1", badgeText(1))
        assertEquals("99", badgeText(99))
    }

    @Test
    fun badgeText_lebihDariSembilanPuluhSembilan() {
        assertEquals("99+", badgeText(100))
        assertEquals("99+", badgeText(1234))
    }

    @Test
    fun mainTab_limaTabDenganUrutanSesuaiSerahTerima() {
        assertEquals(
            listOf(MainTab.HOME, MainTab.BROWSE, MainTab.UPDATES, MainTab.DOWNLOADS, MainTab.HISTORY),
            MainTab.entries.toList(),
        )
    }

    @Test
    fun tabIconScale_ditekanPalingKecil() {
        assertEquals(0.82f, tabIconScale(pressed = true, selected = false), 0f)
        assertEquals(0.82f, tabIconScale(pressed = true, selected = true), 0f)
    }

    @Test
    fun tabIconScale_terpilihLebihBesarDariNormal() {
        assertEquals(1.12f, tabIconScale(pressed = false, selected = true), 0f)
        assertEquals(1f, tabIconScale(pressed = false, selected = false), 0f)
        assertTrue(tabIconScale(false, true) > tabIconScale(false, false))
    }
}
