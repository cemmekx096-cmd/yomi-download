// app/src/main/java/id/yomi/app/ui/AnimePlayViewModel.kt
package id.yomi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.yomi.app.App
import id.yomi.app.Sources
import id.yomi.app.adapter.PlayDecision
import id.yomi.app.contract.SeriesId
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.local.LocalIds
import id.yomi.app.player.EpisodeResolver
import id.yomi.app.player.PlayerSources
import id.yomi.app.player.PrefsQualityStore
import id.yomi.app.player.QualityChoice
import id.yomi.app.player.QualityMenu
import id.yomi.app.player.QualityOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Memutar sebuah episode dari halaman anime baru: episode lokal, file hasil unduhan, atau streaming
 * (bertanya kualitas bila sumber menawarkan lebih dari satu). Logika memilih cara ada di [PlayDecision].
 */
class AnimePlayViewModel(app: Application) : AndroidViewModel(app) {

    private val application get() = getApplication<App>()
    private val qualityStore = PrefsQualityStore(app)

    /** Pilihan kualitas yang menunggu jawaban pengguna. */
    class Pending(
        val episodeId: String,
        val episode: SEpisode,
        val seriesTitle: String,
        val options: List<QualityOption>,
        val recommended: QualityOption?,
        val onReady: (PlayRequest) -> Unit,
    )

    var pending by mutableStateOf<Pending?>(null)
        private set

    /** True selama meminta link ke sumber. */
    var resolving by mutableStateOf(false)
        private set

    /** Pesan galat singkat untuk ditampilkan; null bila tidak ada. */
    var error by mutableStateOf<String?>(null)

    fun play(episodeId: String, onReady: (PlayRequest) -> Unit) {
        if (resolving) return
        error = null
        resolving = true
        viewModelScope.launch {
            try {
                start(episodeId, onReady)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            } finally {
                resolving = false
            }
        }
    }

    private suspend fun start(episodeId: String, onReady: (PlayRequest) -> Unit) {
        val library = application.library
        val row = library.episodeRow(episodeId)
        val seriesTitle = row?.let { library.seriesRow(SeriesId(it.seriesId))?.title }.orEmpty()
        val name = PlayDecision.episodeName(row?.title, row?.number ?: 0f)
        val file = application.downloadAdapter.playableFile(episodeId)
        when (PlayDecision.kindOf(episodeId, hasDownloadedFile = file != null)) {
            PlayDecision.Kind.LOCAL -> {
                val uri = LocalIds.uriOf(episodeId) ?: return
                onReady(PlayRequest.Stream(PlayerSources.local(uri), name.withSeries(seriesTitle), PlayDecision.progressKey(episodeId)))
            }
            PlayDecision.Kind.FILE -> onReady(PlayRequest.File(checkNotNull(file), PlayDecision.progressKey(episodeId)))
            PlayDecision.Kind.INVALID -> error = "Episode ini tidak dikenali."
            PlayDecision.Kind.STREAM -> {
                val (sourceKey, url) = checkNotNull(EpisodeKey.parse(episodeId))
                val source = Sources.byKey(sourceKey)
                if (source == null) {
                    error = "Sumber $sourceKey tidak tersedia."
                    return
                }
                val episode = SEpisode.create().apply {
                    this.url = url
                    this.name = name
                    episode_number = row?.number ?: -1f
                }
                val resolver = EpisodeResolver(source)
                val options = resolver.options(episode).getOrElse {
                    error = it.message ?: "Gagal meminta link video."
                    return
                }
                if (options.size == 1) {
                    finish(resolver, options.first(), episode, episodeId, seriesTitle, onReady)
                } else {
                    pending = Pending(
                        episodeId, episode, seriesTitle, options,
                        QualityMenu.recommend(options, qualityStore.get()), onReady,
                    )
                }
            }
        }
    }

    /** Pengguna memilih satu baris kualitas/penyedia. */
    fun choose(option: QualityOption) {
        val p = pending ?: return
        pending = null
        qualityStore.put(QualityChoice.of(option))
        val source = Sources.byKey(EpisodeKey.parse(p.episodeId)?.first.orEmpty()) ?: return
        finish(EpisodeResolver(source), option, p.episode, p.episodeId, p.seriesTitle, p.onReady)
    }

    fun dismiss() {
        pending = null
    }

    private fun finish(
        resolver: EpisodeResolver,
        option: QualityOption,
        episode: SEpisode,
        episodeId: String,
        seriesTitle: String,
        onReady: (PlayRequest) -> Unit,
    ) {
        val resolved = resolver.resolved(option, episode, seriesTitle)
        onReady(PlayRequest.Stream(resolved.source, resolved.title, PlayDecision.progressKey(episodeId)))
    }

    private fun String.withSeries(seriesTitle: String): String =
        if (seriesTitle.isBlank()) this else "$seriesTitle - $this"
}
