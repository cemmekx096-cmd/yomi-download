// app/src/main/java/id/yomi/app/ui/StatsViewModel.kt
package id.yomi.app.ui

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.App
import id.yomi.app.contract.AppStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Layar Statistik: mengikuti [App.stats] selama layar hidup. */
class StatsViewModel(app: Application) : AndroidViewModel(app) {

    var stats by mutableStateOf<AppStats?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            try {
                (app as App).stats.stats().collect { stats = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("YomiStats", "Gagal menghitung statistik: $e")
                error = "Gagal menghitung statistik: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }
}
