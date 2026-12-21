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
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.library.LibraryMappers
import id.yomi.app.player.WatchRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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
    /** Task unduhan satu anime (id unduhan "sumber/alamat"), untuk status unduhan tiap episode. */
    private val downloadTasks: (String) -> Flow<List<DownloadTaskEntity>>,
    /** Mode penyamaran aktif? Dibaca saat dipakai. */
    private val incognito: () -> Boolean,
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

    override fun observeSeries(id: SeriesId): Flow<Series?> =
        store.observeSeries(id).map { row -> row?.let(LibraryMappers::toSeries) }

    override fun observeEpisodes(id: SeriesId, options: EpisodeListOptions): Flow<List<Episode>> =
        combine(
            store.observeEpisodes(id),
            downloadTasks(DownloadMapping.downloadSeriesIdOf(id.value)),
        ) { rows, tasks -> PageMapping.episodes(rows, PageMapping.downloads(tasks), options) }

    override suspend fun refresh(id: SeriesId) {
        refresher.refreshSeries(id.value)
    }

    /** Mode penyamaran: tidak menandai ditonton (aturan kontrak). */
    override suspend fun markWatched(episodeIds: Set<EpisodeId>, watched: Boolean) {
        if (incognito()) return
        val ids = episodeIds.mapTo(HashSet()) { it.value }
        val seriesId = seriesOf(ids.firstOrNull() ?: return) ?: return
        store.saveEpisodes(PageMapping.withWatched(store.episodes(seriesId), ids, watched))
    }

    override suspend fun markPreviousWatched(episodeId: EpisodeId) {
        if (incognito()) return
        val seriesId = seriesOf(episodeId.value) ?: return
        val rows = store.episodes(seriesId)
        store.saveEpisodes(PageMapping.withWatched(rows, PageMapping.idsBefore(rows, episodeId.value), true))
    }

    override suspend fun markFollowingWatched(episodeId: EpisodeId) {
        if (incognito()) return
        val seriesId = seriesOf(episodeId.value) ?: return
        val rows = store.episodes(seriesId)
        store.saveEpisodes(PageMapping.withWatched(rows, PageMapping.idsAfter(rows, episodeId.value), true))
    }

    override suspend fun setBookmarked(episodeIds: Set<EpisodeId>, bookmarked: Boolean) {
        val ids = episodeIds.mapTo(HashSet()) { it.value }
        val seriesId = seriesOf(ids.firstOrNull() ?: return) ?: return
        store.saveEpisodes(PageMapping.withBookmarked(store.episodes(seriesId), ids, bookmarked))
    }

    override suspend fun resumeTarget(seriesId: SeriesId): ResumeTarget =
        PageMapping.resumeTarget(store.episodes(seriesId))

    /** Catatan dari pemutar; aturan kapan disimpan sama dengan pemutar ([WatchRules]); penyamaran tidak mencatat. */
    override suspend fun savePosition(episodeId: EpisodeId, positionMs: Long, durationMs: Long) {
        val progress = WatchRules.toStore(positionMs, durationMs, System.currentTimeMillis(), ended = false)
        store.recordProgress(episodeId.value, progress, incognito())
    }

    /** Id anime pustaka dari id episode ("<sumber>/<alamat episode>"); null bila bentuknya salah. */
    private suspend fun seriesOf(episodeId: String): SeriesId? =
        store.seriesIdOfEpisode(episodeId)?.let { SeriesId(it) }
}
