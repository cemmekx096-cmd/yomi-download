// app/src/main/java/id/yomi/app/ui/DownloadsTabViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.library.DownloadedSeries
import id.yomi.app.library.DownloadedSeriesInput
import id.yomi.app.library.DownloadedSeriesItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Tab Unduhan di Beranda: anime yang punya minimal satu episode selesai diunduh (disukai atau tidak). */
class DownloadsTabViewModel(app: Application) : AndroidViewModel(app) {

    var items by mutableStateOf<List<DownloadedSeriesItem>>(emptyList())
        private set

    var loaded by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                (app as App).engine.repository.observeDownloadedSeries().collect { rows ->
                    items = DownloadedSeries.build(
                        rows.map { DownloadedSeriesInput(it.seriesId, it.seriesTitle, it.coverUrl, it.episodeCount) },
                    )
                    loaded = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("YomiDownloads", "Gagal memuat unduhan: $e")
                error = "Gagal memuat: ${e.message ?: e.javaClass.simpleName}"
                loaded = true
            }
        }
    }
}
