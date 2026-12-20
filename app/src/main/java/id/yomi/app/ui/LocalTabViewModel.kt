// app/src/main/java/id/yomi/app/ui/LocalTabViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.SeriesSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Tab "Dari perangkat": pilihan folder, status pindai, dan daftar anime lokal dari pustaka. */
class LocalTabViewModel(app: Application) : AndroidViewModel(app) {
    private val local = (app as App).localLibrary

    var series by mutableStateOf<List<SeriesSummary>>(emptyList())
        private set
    var folderLabel by mutableStateOf<String?>(local.folderLabel())
        private set
    var scanning by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                (app as App).library.localSeries().collect { series = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("YomiLocal", "Gagal membaca anime lokal: $e")
            }
        }
        viewModelScope.launch { local.scanning.collect { scanning = it } }
        viewModelScope.launch { local.message.collect { message = it } }
        viewModelScope.launch { local.folder.collect { folderLabel = local.folderLabel() } }
        // Pindai otomatis sekali saat tab pertama dibuka bila folder sudah dipilih.
        viewModelScope.launch { local.rescan() }
    }

    fun pick(tree: Uri) {
        viewModelScope.launch { local.setFolder(tree) }
    }

    fun rescan() {
        viewModelScope.launch { local.rescan() }
    }
}
