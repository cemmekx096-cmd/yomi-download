// app/src/main/java/id/yomi/app/library/LibraryStore.kt
package id.yomi.app.library

import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.library.db.dao.LibraryDao
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Bagian Home dari pustaka: Disukai, Dari perangkat, dan menyimpan/menyukai anime. Tipis: logika
 * ada di [LibraryMappers] dan [LibraryFilter] yang sudah dites; kelas ini hanya menyambung ke DAO.
 * Nantinya dibungkus oleh implementasi LibraryRepository lengkap.
 */
class LibraryStore(
    private val dao: LibraryDao,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val showNewEpisodeBadge: () -> Boolean = { true },
) {
    fun favorites(query: LibraryQuery = LibraryQuery()): Flow<List<SeriesSummary>> =
        summaries(dao.observeFavorites(), query)

    fun localSeries(query: LibraryQuery = LibraryQuery()): Flow<List<SeriesSummary>> =
        summaries(dao.observeLocalSeries(), query)

    private fun summaries(source: Flow<List<LibrarySeriesEntity>>, query: LibraryQuery): Flow<List<SeriesSummary>> =
        combine(source, dao.observeEpisodeCounts()) { series, counts ->
            val byId = counts.associateBy { it.seriesId }
            series
                .map { LibraryMappers.toSummary(it, byId[it.seriesId], showNewEpisodeBadge = showNewEpisodeBadge()) }
                .filter { LibraryFilter.matches(it.title, it.genres, query) }
        }

    /** Apakah anime ini disukai; false bila belum tersimpan. */
    fun isFavorite(id: SeriesId): Flow<Boolean> = dao.observeSeries(id.value).map { it?.isFavorite == true }

    /** Menyimpan atau memperbarui detail anime dari sumber tanpa menghapus status milik pengguna. */
    suspend fun saveFromSource(info: SeriesInfo, sourceName: String?) {
        val merged = LibraryMappers.mergeFromSource(dao.series(info.id.value), info, sourceName, now())
        dao.upsertSeries(merged)
    }

    /** Menyukai atau membatalkan. Anime harus sudah tersimpan (lewat [saveFromSource]); mengembalikan false bila belum. */
    suspend fun setFavorite(id: SeriesId, favorite: Boolean): Boolean =
        dao.setFavorite(id.value, favorite, if (favorite) now() else 0L) > 0
}
