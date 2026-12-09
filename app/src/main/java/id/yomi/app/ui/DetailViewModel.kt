package id.yomi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.yomi.app.Sources
import id.yomi.app.player.EpisodeResolver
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

    private val resolver = EpisodeResolver(source)

    /** Url episode yang sedang diminta link videonya, null bila tidak ada. */
    var resolvingUrl by mutableStateOf<String?>(null)
        private set
    var playError by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    /** Meminta link video episode lalu memanggil [onReady]. Satu permintaan sekali waktu. */
    fun play(episode: SEpisode, onReady: (PlayRequest.Stream) -> Unit) {
        if (resolvingUrl != null) return
        resolvingUrl = episode.url
        playError = null
        viewModelScope.launch {
            try {
                val result = resolver.resolve(episode, detail?.title.orEmpty())
                result.onSuccess { onReady(PlayRequest.Stream(it.source, it.title)) }
                result.onFailure { playError = it.message }
            } finally {
                resolvingUrl = null
            }
        }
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
