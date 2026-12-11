// app/src/main/java/id/yomi/app/ui/SourceSettingsViewModel.kt
package id.yomi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import id.yomi.app.cookies.CookieSettings
import id.yomi.app.cookies.CookieSourceSpec
import id.yomi.app.cookies.CookieSources
import id.yomi.app.cookies.CookieStatus
import id.yomi.app.cookies.CookieStatusBuilder
import id.yomi.app.cookies.PrefsCookieStore

/** Pengaturan cookie untuk satu sumber (sekarang KissKH). Status dihitung langsung dari isian. */
class SourceSettingsViewModel(app: Application) : AndroidViewModel(app) {
    val spec: CookieSourceSpec = CookieSources.kisskh
    private val store = PrefsCookieStore(app)

    private var saved = store.load(spec.key)

    var rawCookies by mutableStateOf(saved.rawCookies)
        private set
    var userAgent by mutableStateOf(saved.userAgent)
        private set

    /** Pesan singkat setelah Simpan atau Hapus; hilang saat isian diubah. */
    var notice by mutableStateOf<String?>(null)
        private set

    val current: CookieSettings get() = CookieSettings(rawCookies, userAgent)

    val dirty: Boolean get() = current.rawCookies.trim() != saved.rawCookies || current.userAgent.trim() != saved.userAgent

    fun status(): CookieStatus = CookieStatusBuilder.build(spec, current, System.currentTimeMillis() / 1000)

    fun onCookies(value: String) {
        rawCookies = value
        notice = null
    }

    fun onUserAgent(value: String) {
        userAgent = value
        notice = null
    }

    fun save() {
        store.save(spec.key, current)
        saved = store.load(spec.key)
        rawCookies = saved.rawCookies
        userAgent = saved.userAgent
        notice = "Tersimpan."
    }

    fun clear() {
        store.clear(spec.key)
        saved = CookieSettings()
        rawCookies = ""
        userAgent = ""
        notice = "Dihapus."
    }
}
