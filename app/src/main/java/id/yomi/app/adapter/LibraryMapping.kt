// app/src/main/java/id/yomi/app/adapter/LibraryMapping.kt
package id.yomi.app.adapter

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.library.DownloadedSeriesItem
import id.yomi.app.library.HistoryItem
import id.yomi.app.library.LibraryFilter
import id.yomi.app.library.SeriesIds
import id.yomi.app.library.UpdateItem

/**
 * Menerjemahkan model pustaka internal (Diperbarui, Riwayat, Diunduh) ke model kontrak yang dipakai
 * UI baru. Murni, tanpa Android, dites di JVM.
 */
object LibraryMapping {

    /** Sumber dari id anime pustaka ("<kunci sumber>:<alamat>"); null untuk anime lokal atau id tak dikenal. */
    fun sourceIdOf(seriesId: String): SourceId? {
        val key = SeriesIds.parse(seriesId)?.first ?: return null
        return if (key == "local") null else SourceId(key)
    }

    /** Satu baris Diperbarui menjadi kartu: lencana jumlah episode baru, dan tanda suka (Diperbarui hanya berisi anime yang disukai). */
    fun updateSummary(item: UpdateItem): SeriesSummary = SeriesSummary(
        id = SeriesId(item.seriesId),
        sourceId = sourceIdOf(item.seriesId),
        title = item.title,
        coverUrl = item.coverUrl,
        badges = PosterBadges(isFavorite = true, newEpisodeCount = item.newCount),
    )

    fun updateGroups(groups: List<DatedGroup<UpdateItem>>): List<DatedGroup<SeriesSummary>> =
        groups.map { g -> DatedGroup(g.dayStartMillis, g.items.map(::updateSummary)) }

    /** Satu entri Riwayat menjadi kartu; teks episode terakhir ada di subtitle. */
    fun historySummary(item: HistoryItem): SeriesSummary = SeriesSummary(
        id = SeriesId(item.seriesId),
        sourceId = sourceIdOf(item.seriesId),
        title = item.title,
        coverUrl = item.coverUrl,
        subtitle = "Episode ${numberText(item.episodeNumber)}",
    )

    fun historyGroups(groups: List<DatedGroup<HistoryItem>>): List<DatedGroup<SeriesSummary>> =
        groups.map { g -> DatedGroup(g.dayStartMillis, g.items.map(::historySummary)) }

    /** Anime yang punya episode terunduh; id kontrak sama dengan id pustaka ("<sumber>:<alamat>"). */
    fun downloadedSummary(item: DownloadedSeriesItem): SeriesSummary = SeriesSummary(
        id = SeriesId(SeriesIds.of(item.sourceKey, item.ref)),
        sourceId = if (item.sourceKey == "local") null else SourceId(item.sourceKey),
        title = item.title,
        coverUrl = item.coverUrl,
        badges = PosterBadges(downloadedEpisodeCount = item.episodeCount),
    )

    /** Daftar Diunduh dengan pencarian Home (judul; genre tidak diketahui di sini). */
    fun downloadedList(items: List<DownloadedSeriesItem>, query: LibraryQuery): List<SeriesSummary> =
        items.map(::downloadedSummary).filter { LibraryFilter.matches(it.title, it.genres, query) }

    /** 12 menjadi "12", 12.5 menjadi "12.5". */
    fun numberText(number: Float): String =
        if (number % 1f == 0f) number.toInt().toString() else number.toString()
}
