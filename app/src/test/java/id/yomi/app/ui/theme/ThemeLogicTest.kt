package id.yomi.app.ui.theme

import id.yomi.app.contract.ColorSchemeId
import id.yomi.app.contract.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeLogicTest {

    @Test
    fun resolveDark_modeSistemMengikutiSistem() {
        assertTrue(ThemeMode.SYSTEM.resolveDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.resolveDark(systemDark = false))
    }

    @Test
    fun resolveDark_modeTerangDanGelapMengabaikanSistem() {
        assertFalse(ThemeMode.LIGHT.resolveDark(systemDark = true))
        assertTrue(ThemeMode.DARK.resolveDark(systemDark = false))
    }

    @Test
    fun isDynamicColorAvailable_mulaiAndroid12() {
        assertFalse(isDynamicColorAvailable(30))
        assertTrue(isDynamicColorAvailable(31))
        assertTrue(isDynamicColorAvailable(34))
    }

    @Test
    fun effectiveColorScheme_dinamisJatuhKeYomiBilaTidakTersedia() {
        assertEquals(ColorSchemeId.YOMI, effectiveColorScheme(ColorSchemeId.DYNAMIC, dynamicAvailable = false))
        assertEquals(ColorSchemeId.DYNAMIC, effectiveColorScheme(ColorSchemeId.DYNAMIC, dynamicAvailable = true))
    }

    @Test
    fun effectiveColorScheme_skemaLainTidakBerubah() {
        for (scheme in ColorSchemeId.entries.filter { it != ColorSchemeId.DYNAMIC }) {
            assertEquals(scheme, effectiveColorScheme(scheme, dynamicAvailable = false))
        }
    }
}
