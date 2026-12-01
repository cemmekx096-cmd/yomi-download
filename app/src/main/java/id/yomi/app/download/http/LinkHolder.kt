// app/src/main/java/id/yomi/app/download/http/LinkHolder.kt
package id.yomi.app.download.http

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** URL dan header yang dipakai untuk mengunduh. */
data class LinkInfo(val url: String, val headers: Map<String, String> = emptyMap())

/** Meminta URL baru dari sumber (resolveMedia). Mengembalikan null bila gagal atau tidak ada link baru. */
fun interface LinkRefresher {
    suspend fun refresh(): LinkInfo?
}

/** Link beserta nomor versinya; nomor naik setiap kali link diperbarui. */
data class LinkSnapshot(val info: LinkInfo, val version: Int)

/**
 * Menyimpan link yang sedang dipakai dan memperbaruinya sekali saja bila banyak koneksi serentak
 * mendapat 403 karena link yang sama kedaluwarsa: koneksi yang terlambat melihat versi sudah naik
 * dan langsung memakai link baru tanpa menghubungi sumber lagi.
 */
class LinkHolder(initial: LinkInfo, private val refresher: LinkRefresher? = null) {

    private val mutex = Mutex()

    @Volatile
    private var snapshot = LinkSnapshot(initial, 0)

    fun snapshot(): LinkSnapshot = snapshot

    /**
     * Dipanggil oleh koneksi yang gagal memakai link versi [seenVersion]. Mengembalikan link terbaru,
     * atau null bila sumber tidak memberi link baru (atau tidak ada pemuat ulang).
     */
    suspend fun refresh(seenVersion: Int): LinkInfo? = mutex.withLock {
        val current = snapshot
        if (current.version > seenVersion) return@withLock current.info
        val fresh = refresher?.refresh() ?: return@withLock null
        snapshot = LinkSnapshot(fresh, current.version + 1)
        fresh
    }
}
