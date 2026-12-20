// path: app/src/main/java/id/yomi/app/ui/home/HomeModels.kt
package id.yomi.app.ui.home

import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary

/** Tiga tab dalam Home, urutan sama dengan dokumen serah terima. */
enum class HomeTab { FAVORITES, LOCAL, DOWNLOADED }

/** Keadaan layar Home. Immutable, dipakai langsung oleh [HomeScreen]. */
data class HomeUiState(
    val tab: HomeTab = HomeTab.FAVORITES,
    val query: String = "",
    val favorites: List<SeriesSummary> = emptyList(),
    val local: List<SeriesSummary> = emptyList(),
    val downloaded: List<SeriesSummary> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
) {
    /** Judul untuk tab yang sedang dibuka. */
    fun itemsOfTab(): List<SeriesSummary> = when (tab) {
        HomeTab.FAVORITES -> favorites
        HomeTab.LOCAL -> local
        HomeTab.DOWNLOADED -> downloaded
    }

    /** True bila pengguna sedang mencari (kotak pencarian tidak kosong). */
    val isSearching: Boolean
        get() = query.isNotBlank()
}

interface HomeActions {
    fun onTab(tab: HomeTab)
    fun onQuery(text: String)
    fun onSeries(id: SeriesId)
    fun onSettings()
}

/** Teks pencarian Home menjadi [LibraryQuery]: dipangkas, dan kosong dianggap tanpa pencarian. */
fun libraryQueryOf(text: String): LibraryQuery = LibraryQuery(text = text.trim().ifEmpty { null })
