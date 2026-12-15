// app/src/main/java/id/yomi/app/library/WatchRecorder.kt
package id.yomi.app.library

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.player.WatchProgress

/** Aturan mencatat tontonan ke baris episode pustaka. Murni. */
object WatchRecorder {

    /**
     * Baris episode setelah menerima catatan [progress] dari pemutar.
     *  - Mode penyamaran: tidak mencatat apa pun.
     *  - [progress] null (pemutar membuang catatan karena posisi terlalu awal): posisi kembali 0; status
     *    ditonton dan waktu terakhir ditonton tidak berubah.
     *  - Selain itu: status "ditonton" bersifat lengket (menonton ulang sebagian tidak membatalkannya),
     *    posisi 0 bila ditonton tuntas, durasi diperbarui bila diketahui, dan penanda "baru" dibersihkan.
     */
    fun record(e: LibraryEpisodeEntity, progress: WatchProgress?, incognito: Boolean): LibraryEpisodeEntity {
        if (incognito) return e
        if (progress == null) return if (e.positionMs == 0L) e else e.copy(positionMs = 0L)
        return e.copy(
            watched = e.watched || progress.watched,
            positionMs = if (progress.watched) 0L else progress.positionMs,
            durationMs = progress.durationMs.takeIf { it > 0L } ?: e.durationMs,
            lastWatchedAtMillis = progress.updatedAtMs,
            isNew = false,
        )
    }
}
