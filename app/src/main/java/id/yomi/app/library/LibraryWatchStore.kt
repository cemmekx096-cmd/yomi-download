// app/src/main/java/id/yomi/app/library/LibraryWatchStore.kt
package id.yomi.app.library

import android.util.Log
import id.yomi.app.player.WatchProgress
import id.yomi.app.player.WatchStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * [WatchStore] untuk pemutar: catatan tetap ditulis ke penyimpanan lama [inner] (yang masih dibaca layar
 * Detail), lalu disalin ke pustaka untuk lencana poster, tombol lanjut, dan riwayat. Hanya kunci
 * "ep:<kunci sumber>/<url episode>" yang disalin; file lokal diabaikan. Penulisan ke database dilakukan
 * berurutan di satu thread supaya catatan lama tidak menimpa yang baru. Galat database hanya dicatat di log.
 */
class LibraryWatchStore(
    private val inner: WatchStore,
    private val library: LibraryStore,
    private val incognito: () -> Boolean = { false },
) : WatchStore {

    private val scope = CoroutineScope(SupervisorJob() + SINGLE)

    override fun get(key: String): WatchProgress? = inner.get(key)

    override fun put(key: String, progress: WatchProgress) {
        inner.put(key, progress)
        mirror(key, progress)
    }

    override fun remove(key: String) {
        inner.remove(key)
        mirror(key, null)
    }

    private fun mirror(key: String, progress: WatchProgress?) {
        if (!key.startsWith(PREFIX)) return
        val episodeId = key.removePrefix(PREFIX)
        val hide = incognito()
        scope.launch {
            try {
                library.recordProgress(episodeId, progress, hide)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mencatat tontonan ke pustaka ($episodeId): $e")
            }
        }
    }

    private companion object {
        const val PREFIX = "ep:"
        const val TAG = "YomiLibrary"
        val SINGLE = Executors.newSingleThreadExecutor { r -> Thread(r, "yomi-library-watch").apply { isDaemon = true } }
            .asCoroutineDispatcher()
    }
}
