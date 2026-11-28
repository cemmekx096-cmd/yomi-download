package id.animehub.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.animehub.app.Sources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class DetailViewModel(handle: SavedStateHandle) : ViewModel() {

    private val source = Sources.default
    private val animeId: String = checkNotNull(handle["id"])

    var detail by mutableStateOf<SAnime?>(null)
        private set
    var episodes by mutableStateOf<List<SEpisode>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun load() {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val seed = SAnime.create().apply {
                    url = animeId
                    title = ""
                }
                coroutineScope {
                    val d = async { source.getAnimeDetails(seed) }
                    val e = async { source.getEpisodeList(seed) }
                    detail = d.await()
                    episodes = e.await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            } finally {
                loading = false
            }
        }
    }
}
