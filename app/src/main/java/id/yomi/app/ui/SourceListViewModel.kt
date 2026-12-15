// app/src/main/java/id/yomi/app/ui/SourceListViewModel.kt
package id.yomi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.yomi.app.Sources
import id.yomi.app.sources.SourceGuard
import kotlinx.coroutines.launch

/** Daftar sumber untuk layar Sumber: status kesehatan, saklar aktif, dan tombol uji. */
class SourceListViewModel : ViewModel() {

    val keys: List<String> = Sources.keys

    /** Naik tiap catatan kesehatan berubah supaya layar menggambar ulang. */
    var healthTick by mutableIntStateOf(0)
        private set

    /** Kunci sumber yang sedang diuji. */
    var testing by mutableStateOf<Set<String>>(emptySet())
        private set

    fun displayName(key: String): String = Sources.byKey(key)?.name ?: key

    fun health(key: String) = Sources.health.get(key)

    fun setEnabled(key: String, enabled: Boolean) = Sources.setEnabled(key, enabled)

    /** Mengambil halaman populer pertama; hasilnya (berhasil/gagal) tercatat sebagai kesehatan sumber. */
    fun test(key: String) {
        val source = Sources.byKey(key) ?: return
        if (key in testing) return
        testing = testing + key
        viewModelScope.launch {
            try {
                SourceGuard.run(key, Sources.health) { source.getPopularAnime(1) }
            } finally {
                testing = testing - key
                healthTick += 1
            }
        }
    }
}
