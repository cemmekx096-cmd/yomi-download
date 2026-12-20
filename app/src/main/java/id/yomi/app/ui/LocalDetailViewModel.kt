// app/src/main/java/id/yomi/app/ui/LocalDetailViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.SeriesId
import id.yomi.app.library.DetailProgress
import id.yomi.app.library.ResumeInfo
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import id.yomi.app.local.LocalIds
import id.yomi.app.player.PlayerSources
import id.yomi.app.player.WatchProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Halaman anime lokal: data dari pustaka (tanpa sumber), episode adalah file di perangkat. */
class LocalDetailViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {

    private val seriesId = SeriesId(LocalIds.series(checkNotNull(handle.get<String>("id"))))
    private val library get() = getApplication<App>().library

    var series by mutableStateOf<LibrarySeriesEntity?>(null)
        private set
    var episodes by mutableStateOf<List<LibraryEpisodeEntity>>(emptyList())
        private set

    /** Catatan tontonan per alamat file episode. */
    var progress by mutableStateOf<Map<String, WatchProgress>>(emptyMap())
        private set
    var resume by mutableStateOf<ResumeInfo?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                library.observeSeries(seriesId).collect { series = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal membaca anime lokal: $e")
            }
        }
        viewModelScope.launch {
            try {
                library.observeEpisodes(seriesId).collect { rows ->
                    episodes = rows
                    progress = DetailProgress.byUrl(rows, LocalIds.SOURCE_KEY)
                    resume = DetailProgress.resume(rows, LocalIds.SOURCE_KEY)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal membaca episode lokal: $e")
            }
        }
    }

    fun toggleFavorite() {
        val target = series?.isFavorite != true
        viewModelScope.launch {
            try {
                library.setFavorite(seriesId, target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "Gagal mengubah Disukai: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    fun play(episode: LibraryEpisodeEntity, onReady: (PlayRequest.Stream) -> Unit) {
        val uri = LocalIds.uriOf(episode.episodeId)
        if (uri == null) {
            error = "Alamat file episode tidak dikenali."
            return
        }
        error = null
        onReady(PlayRequest.Stream(PlayerSources.local(uri), episode.title ?: seriesTitle(), "ep:${episode.episodeId}"))
    }

    /** Memutar episode tujuan tombol lanjut nonton. */
    fun playResume(onReady: (PlayRequest.Stream) -> Unit) {
        val target = resume ?: return
        episodes.firstOrNull { it.episodeId == target.episodeId }?.let { play(it, onReady) }
    }

    private fun seriesTitle(): String = series?.title.orEmpty()

    private companion object {
        const val TAG = "YomiLocal"
    }
}
