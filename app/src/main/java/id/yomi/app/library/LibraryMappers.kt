// app/src/main/java/id/yomi/app/library/LibraryMappers.kt
package id.yomi.app.library

import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesOrigin
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.library.db.entity.EpisodeCountRow
import id.yomi.app.library.db.entity.LibrarySeriesEntity

/** Pemetaan entitas pustaka ke model kontrak dan sebaliknya. Murni. */
object LibraryMappers {

    fun origin(name: String): SeriesOrigin = SeriesOrigin.values().firstOrNull { it.name == name } ?: SeriesOrigin.SOURCE

    fun status(name: String): SeriesStatus = SeriesStatus.values().firstOrNull { it.name == name } ?: SeriesStatus.UNKNOWN

    fun toSummary(
        e: LibrarySeriesEntity,
        counts: EpisodeCountRow?,
        downloadedEpisodes: Int = 0,
        showNewEpisodeBadge: Boolean = true,
    ): SeriesSummary = SeriesSummary(
        id = SeriesId(e.seriesId),
        sourceId = e.sourceId?.let { SourceId(it) },
        title = e.title,
        coverUrl = e.coverUrl,
        subtitle = null,
        genres = GenreCodec.decode(e.genres),
        badges = PosterBadgeCalculator.calculate(
            isFavorite = e.isFavorite,
            totalEpisodes = counts?.total ?: e.totalEpisodes,
            watchedEpisodes = counts?.watched ?: 0,
            newEpisodes = counts?.newCount ?: 0,
            downloadedEpisodes = downloadedEpisodes,
            showNewEpisodeBadge = showNewEpisodeBadge,
        ),
    )

    fun toSeries(e: LibrarySeriesEntity): Series = Series(
        id = SeriesId(e.seriesId),
        origin = origin(e.origin),
        sourceId = e.sourceId?.let { SourceId(it) },
        sourceName = e.sourceName,
        title = e.title,
        coverUrl = e.coverUrl,
        description = e.description,
        genres = GenreCodec.decode(e.genres),
        status = status(e.status),
        languageTag = e.languageTag,
        languageLabel = e.languageLabel,
        totalEpisodes = e.totalEpisodes,
        isFavorite = e.isFavorite,
        folderName = e.folderName,
    )

    /**
     * Menggabungkan detail baru dari sumber ke baris yang sudah ada. Data sumber (judul, cover, deskripsi,
     * genre, status, jumlah episode) diperbarui; milik pengguna (disukai, riwayat, tanggal ditambahkan,
     * folder) dipertahankan. Tanpa baris lama, anime baru dibuat tidak disukai.
     */
    fun mergeFromSource(
        existing: LibrarySeriesEntity?,
        info: SeriesInfo,
        sourceName: String?,
        nowMillis: Long,
    ): LibrarySeriesEntity {
        val base = existing ?: LibrarySeriesEntity(
            seriesId = info.id.value,
            origin = SeriesOrigin.SOURCE.name,
            title = info.title,
            addedAtMillis = nowMillis,
        )
        return base.copy(
            origin = SeriesOrigin.SOURCE.name,
            sourceId = info.sourceId.value,
            sourceName = sourceName ?: base.sourceName,
            title = info.title,
            coverUrl = info.coverUrl ?: base.coverUrl,
            description = info.description ?: base.description,
            genres = if (info.genres.isEmpty()) base.genres else GenreCodec.encode(info.genres),
            status = info.status.name,
            languageTag = info.languageTag ?: base.languageTag,
            languageLabel = info.languageLabel ?: base.languageLabel,
            totalEpisodes = if (info.totalEpisodes > 0) info.totalEpisodes else base.totalEpisodes,
            lastRefreshAtMillis = nowMillis,
        )
    }
}
