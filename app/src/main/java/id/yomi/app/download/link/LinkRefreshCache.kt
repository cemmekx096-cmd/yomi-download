// app/src/main/java/id/yomi/app/download/link/LinkRefreshCache.kt
package id.yomi.app.download.link

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Menyatukan permintaan link baru yang datang bersamaan. Unduhan HLS paralel bisa mendapat banyak
 * penolakan sekaligus; tanpa ini tiap penolakan memanggil sumber sendiri-sendiri. Permintaan
 * diproses satu per satu, dan hasil yang masih baru (dalam [ttlMs]) dipakai ulang. Hasil null
 * (gagal) tidak disimpan sehingga percobaan berikutnya tetap bertanya ke sumber. Murni dan teruji.
 */
class LinkRefreshCache<T : Any>(
    private val ttlMs: Long,
    private val clock: () -> Long,
) {
    private val mutex = Mutex()
    private val entries = HashMap<String, Pair<Long, T>>()

    suspend fun get(key: String, loader: suspend () -> T?): T? = mutex.withLock {
        val now = clock()
        entries[key]?.let { (at, value) -> if (now - at in 0 until ttlMs) return@withLock value }
        val fresh = loader()
        if (fresh == null) entries.remove(key) else entries[key] = clock() to fresh
        fresh
    }

    /** Melupakan hasil tersimpan, contoh saat tugas selesai. */
    suspend fun forget(key: String) = mutex.withLock { entries.remove(key); Unit }
}
