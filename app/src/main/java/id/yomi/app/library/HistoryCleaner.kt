// app/src/main/java/id/yomi/app/library/HistoryCleaner.kt
package id.yomi.app.library

import id.yomi.app.player.WatchStore

/** Pintu ke database pustaka untuk menghapus Riwayat; dipisah supaya urutan kerja bisa dites. */
interface HistoryPort {
    /** Id episode yang punya jejak tonton. [seriesIds] null = semua anime. */
    suspend fun historyEpisodeIds(seriesIds: Set<String>?): List<String>

    /** Menghapus waktu tonton dan posisi episode-episode itu, serta menandai anime tidak ada di Riwayat. */
    suspend fun resetHistory(seriesIds: Set<String>?)
}

/**
 * Menghapus anime dari Riwayat. Yang dihapus adalah jejak tonton (waktu dan posisi); tanda "ditonton"
 * tetap. Catatan tonton lama (yomi_watch) ikut dihapus, kalau tidak sinkronisasi berikutnya akan
 * menyalinnya kembali dan Riwayat muncul lagi. Murni; semua akses lewat [HistoryPort] dan [legacy].
 */
class HistoryCleaner(
    private val port: HistoryPort,
    private val legacy: WatchStore,
) {
    /** Menghapus [seriesIds] dari Riwayat; mengembalikan jumlah episode yang dibersihkan. */
    suspend fun removeSeries(seriesIds: Set<String>): Int =
        if (seriesIds.isEmpty()) 0 else run(seriesIds)

    /** Mengosongkan seluruh Riwayat. */
    suspend fun clearAll(): Int = run(null)

    private suspend fun run(seriesIds: Set<String>?): Int {
        val episodes = port.historyEpisodeIds(seriesIds)
        port.resetHistory(seriesIds)
        for (id in episodes) legacy.remove(WATCH_KEY_PREFIX + id)
        return episodes.size
    }

    companion object {
        /** Awalan kunci catatan tonton lama: "ep:<kunci sumber>/<url episode>". */
        const val WATCH_KEY_PREFIX = "ep:"
    }
}
