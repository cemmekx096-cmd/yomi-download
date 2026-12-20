// app/src/main/java/id/yomi/app/ui/HistoryViewModel.kt
package id.yomi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.DatedGroup
import id.yomi.app.library.HistoryItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Riwayat tontonan dari pustaka; diperbarui otomatis saat tontonan dicatat. */
class HistoryViewModel(app: Application) : AndroidViewModel(app) {

    var groups by mutableStateOf<List<DatedGroup<HistoryItem>>>(emptyList())
        private set

    var loaded by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** Menghapus satu anime dari Riwayat. */
    fun remove(seriesId: String) = launchClean { getApplication<App>().historyCleaner.removeSeries(setOf(seriesId)) }

    /** Mengosongkan seluruh Riwayat. */
    fun clearAll() = launchClean { getApplication<App>().historyCleaner.clearAll() }

    private fun launchClean(block: suspend () -> Int) {
        viewModelScope.launch {
            try {
                val n = block()
                android.util.Log.i("YomiLibrary", "Riwayat dibersihkan: $n episode")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiLibrary", "Gagal menghapus riwayat: $e")
                error = "Gagal menghapus: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    init {
        viewModelScope.launch {
            try {
                getApplication<App>().library.historyGroups().collect {
                    groups = it
                    loaded = true
                    error = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiLibrary", "Gagal membaca riwayat: $e")
                error = e.message ?: e.javaClass.simpleName
                loaded = true
            }
        }
    }
}
