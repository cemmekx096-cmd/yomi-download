// path: app/src/test/java/id/yomi/app/ui/anime/EpisodeOptionsLogicTest.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.EpisodeDisplay
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.EpisodeSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeOptionsLogicTest {

    @Test
    fun hasActiveEpisodeFilters_bawaan_tidak_aktif() {
        assertFalse(hasActiveEpisodeFilters(EpisodeListOptions()))
    }

    @Test
    fun hasActiveEpisodeFilters_tiap_filter_menyalakan() {
        assertTrue(hasActiveEpisodeFilters(EpisodeListOptions(filterDownloaded = true)))
        assertTrue(hasActiveEpisodeFilters(EpisodeListOptions(filterUnwatched = true)))
        assertTrue(hasActiveEpisodeFilters(EpisodeListOptions(filterBookmarked = true)))
    }

    @Test
    fun hasActiveEpisodeFilters_urutan_berbeda_dari_bawaan_menyalakan() {
        assertTrue(hasActiveEpisodeFilters(EpisodeListOptions(sortBy = EpisodeSort.NUMBER)))
        assertTrue(hasActiveEpisodeFilters(EpisodeListOptions(descending = true)))
    }

    @Test
    fun hasActiveEpisodeFilters_pilihan_tampilan_tidak_dihitung() {
        val options = EpisodeListOptions(displayMode = EpisodeDisplay.NUMBER, showThumbnail = false)
        assertFalse(hasActiveEpisodeFilters(options))
    }

    @Test
    fun withSort_mengetuk_urutan_yang_sama_membalik_arah() {
        val ascending = EpisodeListOptions(sortBy = EpisodeSort.NUMBER, descending = false)
        val flipped = withSort(ascending, EpisodeSort.NUMBER)
        assertEquals(EpisodeSort.NUMBER, flipped.sortBy)
        assertTrue(flipped.descending)
        assertFalse(withSort(flipped, EpisodeSort.NUMBER).descending)
    }

    @Test
    fun withSort_urutan_lain_dipakai_dengan_arah_tetap() {
        val descending = EpisodeListOptions(sortBy = EpisodeSort.SOURCE, descending = true)
        val changed = withSort(descending, EpisodeSort.UPLOAD_DATE)
        assertEquals(EpisodeSort.UPLOAD_DATE, changed.sortBy)
        assertTrue(changed.descending)
    }

    @Test
    fun withSort_tidak_mengubah_filter_dan_tampilan() {
        val options = EpisodeListOptions(filterBookmarked = true, displayMode = EpisodeDisplay.NUMBER, showThumbnail = false)
        val changed = withSort(options, EpisodeSort.ALPHABETICAL)
        assertTrue(changed.filterBookmarked)
        assertEquals(EpisodeDisplay.NUMBER, changed.displayMode)
        assertFalse(changed.showThumbnail)
    }
}
