// app/src/main/java/id/yomi/app/adapter/LibraryAdapter.kt
package id.yomi.app.adapter

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.LibraryRepository
import id.yomi.app.contract.ResumeTarget
import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.download.db.dao.DownloadedSeriesRow
import id.yomi.app.library.DownloadedSeries
import id.yomi.app.library.DownloadedSeriesInput
import id.yomi.app.library.HistoryCleaner
import id.yomi.app.library.LibraryRefresher
import id.yomi.app.library.LibraryStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pustaka versi kontrak di atas [LibraryStore] yang sudah ada. Bagian untuk halaman anime
 * (observeSeries, observeEpisodes, tanda tonton, dan seterusnya) disambung di batch halaman Anime.
 */
class LibraryAdapter(
    private val store: LibraryStore,
    /** Anime yang punya episode terunduh (dari mesin unduhan). */
    private val downloadedRows: () -> Flow<List<DownloadedSeriesRow>>,
    private val refresher: LibraryRefresher,
    private val cleaner: HistoryCleaner,
) : LibraryRepository {

    override fun favorites(query: LibraryQuery): Flow<List<SeriesSummary>> = store.favorites(query)

    override fun localSeries(query: LibraryQuery): Flow<List<SeriesSummary>> = store.localSeries(query)

    override fun downloadedSeries(query: LibraryQuery): Flow<List<SeriesSummary>> =
        downloadedRows().map { rows ->
            val items = DownloadedSeries.build(
                rows.map { DownloadedSeriesInput(it.seriesId, it.seriesTitle, it.coverUrl, it.episodeCount) },
            )
            LibraryMapping.downloadedList(items, query)
        }

    override fun updates(): Flow<List<DatedGroup<SeriesSummary>>> =
        store.updateGroups().map(LibraryMapping::updateGroups)

    override suspend fun checkUpdates() {
        refresher.checkAll()
    }

    override fun history(): Flow<List<DatedGroup<SeriesSummary>>> =
        store.historyGroups().map(LibraryMapping::historyGroups)

    override suspend fun removeFromHistory(ids: Set<SeriesId>) {
        cleaner.removeSeries(ids.mapTo(HashSet()) { it.value })
    }

    override suspend fun clearHistory() {
        cleaner.clearAll()
    }

    override suspend fun setFavorite(id: SeriesId, favorite: Boolean) {
        store.setFavorite(id, favorite)
    }

    override fun observeSeries(id: SeriesId): Flow<Series?> = notWired("library.observeSeries")
    override fun observeEpisodes(id: SeriesId, options: EpisodeListOptions): Flow<List<Episode>> = notWired("library.observeEpisodes")
    override suspend fun refresh(id: SeriesId): Unit = notWired("library.refresh")
    override suspend fun markWatched(episodeIds: Set<EpisodeId>, watched: Boolean): Unit = notWired("library.markWatched")
    override suspend fun markPreviousWatched(episodeId: EpisodeId): Unit = notWired("library.markPreviousWatched")
    override suspend fun markFollowingWatched(episodeId: EpisodeId): Unit = notWired("library.markFollowingWatched")
    override suspend fun setBookmarked(episodeIds: Set<EpisodeId>, bookmarked: Boolean): Unit = notWired("library.setBookmarked")
    override suspend fun resumeTarget(seriesId: SeriesId): ResumeTarget = notWired("library.resumeTarget")
    override suspend fun savePosition(episodeId: EpisodeId, positionMs: Long, durationMs: Long): Unit = notWired("library.savePosition")
}
