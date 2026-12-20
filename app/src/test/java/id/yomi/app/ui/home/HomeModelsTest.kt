// path: app/src/test/java/id/yomi/app/ui/home/HomeModelsTest.kt
package id.yomi.app.ui.home

import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeModelsTest {

    private fun item(id: String) = SeriesSummary(
        id = SeriesId(id),
        sourceId = null,
        title = id,
        coverUrl = null,
    )

    @Test
    fun libraryQueryOf_memangkasTeks() {
        assertEquals("empress", libraryQueryOf("  empress  ").text)
    }

    @Test
    fun libraryQueryOf_kosongDianggapTanpaPencarian() {
        assertNull(libraryQueryOf("").text)
        assertNull(libraryQueryOf("   ").text)
        assertNull(libraryQueryOf("   ").genre)
    }

    @Test
    fun itemsOfTab_sesuaiTabYangDibuka() {
        val state = HomeUiState(
            favorites = listOf(item("f")),
            local = listOf(item("l1"), item("l2")),
            downloaded = listOf(item("d")),
        )
        assertEquals(listOf("f"), state.copy(tab = HomeTab.FAVORITES).itemsOfTab().map { it.id.value })
        assertEquals(listOf("l1", "l2"), state.copy(tab = HomeTab.LOCAL).itemsOfTab().map { it.id.value })
        assertEquals(listOf("d"), state.copy(tab = HomeTab.DOWNLOADED).itemsOfTab().map { it.id.value })
    }

    @Test
    fun isSearching_bergantungPadaTeks() {
        assertFalse(HomeUiState(query = "").isSearching)
        assertFalse(HomeUiState(query = "   ").isSearching)
        assertTrue(HomeUiState(query = "a").isSearching)
    }

    @Test
    fun urutanTab_sesuaiSerahTerima() {
        assertEquals(listOf(HomeTab.FAVORITES, HomeTab.LOCAL, HomeTab.DOWNLOADED), HomeTab.entries.toList())
    }

    @Test
    fun keadaanAwal_memuatTanpaGalat() {
        val state = HomeUiState(isLoading = true)
        assertTrue(state.isLoading)
        assertNull(state.error)
        assertTrue(state.itemsOfTab().isEmpty())
    }
}
