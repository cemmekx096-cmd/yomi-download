// app/src/main/java/id/yomi/app/ui/SourceSettingsViewModel.kt
package id.yomi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import id.yomi.app.Sources
import id.yomi.app.cookies.CookieSettings
import id.yomi.app.cookies.CookieSourceSpec
import id.yomi.app.cookies.CookieSources
import id.yomi.app.cookies.CookieStatus
import id.yomi.app.cookies.CookieStatusBuilder
import id.yomi.app.cookies.PrefsCookieStore

/**
 * Pengaturan satu sumber (kunci dari rute): pengaturan miliknya sendiri dan, bila sumber itu terdaftar
 * butuh cookie, kolom cookie dan User-Agent. Status cookie dihitung langsung dari isian.
 */
class SourceSettingsViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    val sourceKey: String = handle["key"] ?: ""
    val source: AnimeHttpSource? = Sources.byKey(sourceKey)
    val displayName: String = source?.name ?: sourceKey

    /** Null bila sumber ini tidak terdaftar untuk cookie (bagian cookie disembunyikan). */
    val spec: CookieSourceSpec? = CookieSources.all.firstOrNull { it.key == sourceKey }

    private val store = PrefsCookieStore(app)

    private var saved = store.load(sourceKey)

    var rawCookies by mutableStateOf(saved.rawCookies)
        private set
    var userAgent by mutableStateOf(saved.userAgent)
        private set

    /** Pesan singkat setelah Simpan atau Hapus; hilang saat isian diubah. */
    var notice by mutableStateOf<String?>(null)
        private set

    val current: CookieSettings get() = CookieSettings(rawCookies, userAgent)

    val dirty: Boolean get() = current.rawCookies.trim() != saved.rawCookies || current.userAgent.trim() != saved.userAgent

    fun status(): CookieStatus? =
        spec?.let { CookieStatusBuilder.build(it, current, System.currentTimeMillis() / 1000) }

    fun onCookies(value: String) {
        rawCookies = value
        notice = null
    }

    fun onUserAgent(value: String) {
        userAgent = value
        notice = null
    }

    fun save() {
        store.save(sourceKey, current)
        saved = store.load(sourceKey)
        rawCookies = saved.rawCookies
        userAgent = saved.userAgent
        notice = "Tersimpan."
    }

    fun clear() {
        store.clear(sourceKey)
        saved = CookieSettings()
        rawCookies = ""
        userAgent = ""
        notice = "Dihapus."
    }
}
