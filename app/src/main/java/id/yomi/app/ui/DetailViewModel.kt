package id.yomi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.yomi.app.App
import id.yomi.app.Sources
import id.yomi.app.download.manager.EpisodeDownloadInput
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.download.manager.EpisodeTaskBuilder
import id.yomi.app.download.tracks.LocalTrackFiles
import id.yomi.app.player.EpisodeResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.launch

class DetailViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {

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

    /** Url episode yang sudah dimasukkan ke antrean unduhan selama layar ini hidup. */
    var queuedUrls by mutableStateOf<Set<String>>(emptySet())
        private set

    init {
        load()
    }

    /** Meminta link video episode lalu memasukkannya ke antrean unduhan. */
    fun download(episode: SEpisode) {
        if (resolvingUrl != null) return
        resolvingUrl = episode.url
        playError = null
        viewModelScope.launch {
            try {
                val result = resolver.resolve(episode, detail?.title.orEmpty())
                val resolved = result.getOrElse {
                    playError = it.message
                    return@launch
                }
                val episodeKey = EpisodeKey.compose(EpisodeKey.sourceKey(source.name), episode.url)
                val subtitle = resolved.subtitleUrl?.let { raw ->
                    withContext(Dispatchers.IO) {
                        LocalTrackFiles.stage(
                            raw, episodeKey,
                            EpisodeTaskBuilder.subtitleExtension(raw),
                            File(getApplication<App>().filesDir, "sub_staging"),
                        )
                    }
                }
                val input = EpisodeDownloadInput(
                    sourceKey = EpisodeKey.sourceKey(source.name),
                    sourceName = source.name,
                    seriesRef = animeId,
                    seriesTitle = detail?.title.orEmpty(),
                    coverUrl = detail?.thumbnail_url,
                    episodeRef = episode.url,
                    episodeName = episode.name,
                    episodeNumber = episode.episode_number.takeIf { it > 0f },
                    mediaUrl = resolved.source.uri,
                    headers = resolved.source.headers,
                    kind = resolved.source.kind,
                    quality = resolved.quality,
                    subtitleUrl = subtitle,
                )
                try {
                    getApplication<App>().engine.add(EpisodeTaskBuilder.build(input))
                    queuedUrls = queuedUrls + episode.url
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    playError = "Gagal menambah unduhan: ${e.message ?: e.javaClass.simpleName}"
                }
            } finally {
                resolvingUrl = null
            }
        }
    }

    /** Meminta link video episode lalu memanggil [onReady]. Satu permintaan sekali waktu. */
    fun play(episode: SEpisode, onReady: (PlayRequest.Stream) -> Unit) {
        if (resolvingUrl != null) return
        resolvingUrl = episode.url
        playError = null
        viewModelScope.launch {
            try {
                val result = resolver.resolve(episode, detail?.title.orEmpty())
                result.onSuccess { onReady(
                        PlayRequest.Stream(
                            it.source,
                            it.title,
                            "ep:" + EpisodeKey.compose(EpisodeKey.sourceKey(source.name), episode.url),
                        ),
                    ) }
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
