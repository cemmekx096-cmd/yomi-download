package id.animehub.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import id.animehub.app.Sources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {

    private val source = Sources.default

    var items by mutableStateOf<List<SAnime>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var page = 0
    private var hasNext = true

    init {
        loadNext()
    }

    fun loadNext() {
        if (loading || !hasNext) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val result = source.getPopularAnime(page + 1)
                page += 1
                hasNext = result.hasNextPage
                items = (items + result.animes).distinctBy { it.url }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            } finally {
                loading = false
            }
        }
    }

    fun retry() = loadNext()
}
