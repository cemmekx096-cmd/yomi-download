// app/src/main/java/id/yomi/app/library/LibraryHistoryPort.kt
package id.yomi.app.library

import id.yomi.app.library.db.dao.LibraryDao

/** [HistoryPort] di atas database pustaka. Daftar id dipotong per [CHUNK] karena batas variabel SQLite. */
class LibraryHistoryPort(private val dao: LibraryDao) : HistoryPort {

    override suspend fun historyEpisodeIds(seriesIds: Set<String>?): List<String> =
        if (seriesIds == null) {
            dao.allHistoryEpisodeIds()
        } else {
            seriesIds.chunked(CHUNK).flatMap { dao.historyEpisodeIds(it) }
        }

    override suspend fun resetHistory(seriesIds: Set<String>?) {
        if (seriesIds == null) {
            dao.resetAllEpisodeHistory()
            dao.resetAllSeriesHistory()
        } else {
            for (part in seriesIds.chunked(CHUNK)) {
                dao.resetEpisodeHistory(part)
                dao.resetSeriesHistory(part)
            }
        }
    }

    private companion object {
        const val CHUNK = 500
    }
}
