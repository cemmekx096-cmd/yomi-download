package id.yomi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import id.yomi.app.App
import id.yomi.app.Sources
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.sources.SourceEnablement
import id.yomi.app.sources.SourceGuard
import id.yomi.app.sources.SourceSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    enum class Tab { EXPLORE, FAVORITES, UPDATES, DOWNLOADS, LOCAL }

    var tab by mutableStateOf(Tab.EXPLORE)
        private set

    /** Anime yang disukai, mengikuti database pustaka. */
    var favorites by mutableStateOf<List<SeriesSummary>>(emptyList())
        private set

    fun selectTab(value: Tab) {
        tab = value
    }

    /** Kunci semua sumber yang terpasang, untuk pemilih sumber. */
    var sourceKeys by mutableStateOf(SourceEnablement.enabledKeys(Sources.keys, Sources.disabled.value))
        private set

    /** Sumber yang sedang dijelajahi. */
    var selectedKey by mutableStateOf(SourceSelection.pick(null, Sources.keys, Sources.disabled.value) ?: Sources.keyOf(Sources.default))
        private set

    private val source get() = Sources.byKey(selectedKey) ?: Sources.default

    /** Nama tampilan sumber untuk pemilih. */
    fun displayName(key: String): String = Sources.byKey(key)?.name ?: key

    /** Ganti sumber: daftar dikosongkan dan dimuat ulang dari halaman pertama. */
    fun selectSource(key: String) {
        if (key == selectedKey || key !in sourceKeys) return
        generation += 1
        selectedKey = key
        items = emptyList()
        page = 0
        hasNext = true
        loading = false
        error = null
        loadNext()
    }

    /** Naik tiap ganti sumber supaya hasil muatan sumber lama dibuang. */
    private var generation = 0

    var items by mutableStateOf<List<SAnime>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var page = 0
    private var hasNext = true

    private fun onDisabledChanged(disabled: Set<String>) {
        sourceKeys = SourceEnablement.enabledKeys(Sources.keys, disabled)
        if (selectedKey !in sourceKeys) sourceKeys.firstOrNull()?.let(::selectSource)
    }

    init {
        viewModelScope.launch {
            Sources.disabled.collect(::onDisabledChanged)
        }
        viewModelScope.launch {
            try {
                getApplication<App>().library.favorites().collect { favorites = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiLibrary", "Gagal membaca Disukai: $e")
            }
        }
        loadNext()
    }

    fun loadNext() {
        if (loading || !hasNext) return
        loading = true
        error = null
        val gen = generation
        val key = selectedKey
        val src = source
        val wanted = page + 1
        viewModelScope.launch {
            val result = SourceGuard.run(key, Sources.health) { src.getPopularAnime(wanted) }
            if (gen != generation) return@launch
            result.onSuccess {
                page = wanted
                hasNext = it.hasNextPage
                items = (items + it.animes).distinctBy { a -> a.url }
            }.onFailure {
                error = it.message ?: it.javaClass.simpleName
            }
            loading = false
        }
    }

    fun retry() = loadNext()
}
