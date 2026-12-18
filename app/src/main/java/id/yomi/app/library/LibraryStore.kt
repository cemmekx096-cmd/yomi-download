// app/src/main/java/id/yomi/app/library/LibraryStore.kt
package id.yomi.app.library

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.library.db.dao.LibraryDao
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import id.yomi.app.player.WatchProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.TimeZone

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

    /** Riwayat: satu entri per anime (episode terakhir ditonton), per hari, terbaru di atas. */
    fun historyGroups(): Flow<List<DatedGroup<HistoryItem>>> =
        dao.observeHistoryRows().map { HistoryBuilder.build(it, TimeZone.getDefault()) }

    /** Tab Diperbarui: episode baru anime yang disukai, per hari, terbaru di atas. */
    fun updateGroups(): Flow<List<DatedGroup<UpdateItem>>> =
        dao.observeUpdateRows().map { UpdatesBuilder.build(it, TimeZone.getDefault()) }

    /** Id semua anime yang disukai. */
    suspend fun favoriteIds(): List<String> = dao.favoriteIds()

    /** Menandai semua episode baru sebagai sudah dilihat. */
    suspend fun markUpdatesSeen(): Int = dao.clearAllNew()

    /** Semua episode satu anime (urutan sumber); berubah langsung saat tontonan dicatat. */
    fun observeEpisodes(id: SeriesId): Flow<List<LibraryEpisodeEntity>> = dao.observeEpisodes(id.value)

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

    /**
     * Menyimpan daftar episode dari sumber ke pustaka (anime harus sudah tersimpan lewat [saveFromSource]).
     * [legacy] memberi catatan tontonan lama untuk episode yang belum pernah ditonton di pustaka.
     * Mengembalikan jumlah episode baru yang ditemukan.
     */
    suspend fun syncEpisodes(
        seriesId: SeriesId,
        sourceKey: String,
        fetched: List<SourceEpisodeData>,
        legacy: (episodeId: String) -> WatchProgress?,
    ): Int {
        val existing = dao.episodes(seriesId.value)
        val merged = EpisodeSync.merge(seriesId.value, sourceKey, existing, fetched, now(), legacy)
        dao.upsertEpisodes(merged)
        return EpisodeSync.newCount(existing, merged)
    }

    /** Mencatat tontonan dari pemutar ke baris episode; diabaikan bila episode belum tersimpan. */
    suspend fun recordProgress(episodeId: String, progress: WatchProgress?, incognito: Boolean = false) {
        val current = dao.episode(episodeId) ?: return
        val updated = WatchRecorder.record(current, progress, incognito)
        if (updated != current) dao.upsertEpisodes(listOf(updated))
    }
}
