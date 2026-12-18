// app/src/main/java/id/yomi/app/ui/UpdatesViewModel.kt
package id.yomi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.DatedGroup
import id.yomi.app.library.UpdateItem
import id.yomi.app.library.UpdatesText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Tab Diperbarui: episode baru anime yang disukai, plus tombol periksa sekarang dan tandai dilihat. */
class UpdatesViewModel(app: Application) : AndroidViewModel(app) {

    private val library get() = getApplication<App>().library
    private val refresher get() = getApplication<App>().refresher

    var groups by mutableStateOf<List<DatedGroup<UpdateItem>>>(emptyList())
        private set

    var loaded by mutableStateOf(false)
        private set

    var checking by mutableStateOf(false)
        private set

    /** Ringkasan hasil pemeriksaan terakhir (atau pesan galat). */
    var message by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                library.updateGroups().collect {
                    groups = it
                    loaded = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiUpdates", "Gagal membaca Diperbarui: $e")
                message = "Gagal memuat: ${e.message ?: e.javaClass.simpleName}"
                loaded = true
            }
        }
    }

    fun checkNow() {
        if (checking) return
        checking = true
        message = null
        viewModelScope.launch {
            try {
                val report = refresher.checkAll()
                message = if (report == null) "Pemeriksaan lain masih berjalan" else UpdatesText.summary(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiUpdates", "Gagal memeriksa: $e")
                message = "Gagal memeriksa: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                checking = false
            }
        }
    }

    fun markSeen() {
        viewModelScope.launch {
            try {
                library.markUpdatesSeen()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiUpdates", "Gagal menandai dilihat: $e")
            }
        }
    }
}
