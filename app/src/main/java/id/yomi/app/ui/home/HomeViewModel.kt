// path: app/src/main/java/id/yomi/app/ui/home/HomeViewModel.kt
package id.yomi.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.YomiServices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel tipis untuk Home: hanya memetakan [YomiServices.library] ke [HomeUiState].
 * Tidak ada logika bisnis; aturan Mode penyamaran dan lencana ditangani implementasi layanan.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val services: YomiServices) : ViewModel() {
    private val tab = MutableStateFlow(HomeTab.FAVORITES)
    private val query = MutableStateFlow("")

    private data class Lists(
        val favorites: List<SeriesSummary>,
        val local: List<SeriesSummary>,
        val downloaded: List<SeriesSummary>,
    )

    // Hanya berlangganan ulang saat teks pencarian berubah, bukan saat pindah tab.
    private val lists = query.flatMapLatest { text ->
        val libraryQuery = libraryQueryOf(text)
        combine(
            services.library.favorites(libraryQuery),
            services.library.localSeries(libraryQuery),
            services.library.downloadedSeries(libraryQuery),
        ) { favorites, local, downloaded -> Lists(favorites, local, downloaded) }
    }

    val uiState: StateFlow<HomeUiState> = combine(tab, query, lists) { currentTab, text, lists ->
        HomeUiState(
            tab = currentTab,
            query = text,
            favorites = lists.favorites,
            local = lists.local,
            downloaded = lists.downloaded,
        )
    }
        .catch { error -> emit(HomeUiState(tab = tab.value, query = query.value, error = error.message ?: LOAD_ERROR)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState(isLoading = true))

    fun setTab(newTab: HomeTab) {
        tab.value = newTab
    }

    fun setQuery(text: String) {
        query.value = text
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val LOAD_ERROR = "Gagal memuat pustaka"
    }
}

class HomeViewModelFactory(private val services: YomiServices) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(services) as T
}
