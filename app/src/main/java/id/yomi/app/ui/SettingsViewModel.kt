// app/src/main/java/id/yomi/app/ui/SettingsViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Penghubung layar Pengaturan ke penyimpanan pengaturan app. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as App).settings

    val settings: StateFlow<AppSettings> = repo.settings

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            try {
                repo.update(transform)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("YomiSettings", "Gagal menyimpan pengaturan: $e")
            }
        }
    }
}
