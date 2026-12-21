// app/src/main/java/id/yomi/app/adapter/PageMapping.kt
package id.yomi.app.adapter

import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.EpisodeSort
import id.yomi.app.contract.ResumeTarget
import id.yomi.app.contract.SeriesId
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.repository.TaskMappers
import id.yomi.app.library.EpisodeProgress
import id.yomi.app.library.ResumeTargetCalculator
import id.yomi.app.library.db.entity.LibraryEpisodeEntity

/**
 * Pemetaan untuk halaman anime: baris episode pustaka + status unduhan menjadi [Episode] kontrak,
 * penyaringan dan urutan daftar, tanda tonton/bookmark, dan tujuan tombol play. Murni (tanpa Android).
 */
object PageMapping {

    /** Keadaan unduhan satu episode dari sudut pandang halaman anime. */
    data class EpisodeDownload(val state: EpisodeDownloadState, val percent: Int, val localUri: String?)

    private val NONE = EpisodeDownload(EpisodeDownloadState.NONE, 0, null)

    private fun stateOf(status: DownloadStatus): EpisodeDownloadState? = when (status) {
        DownloadStatus.QUEUED -> EpisodeDownloadState.QUEUED
        DownloadStatus.RUNNING -> EpisodeDownloadState.DOWNLOADING
        DownloadStatus.PAUSED -> EpisodeDownloadState.PAUSED
        DownloadStatus.MERGING -> EpisodeDownloadState.MERGING
        DownloadStatus.COMPLETED -> EpisodeDownloadState.COMPLETED
        DownloadStatus.FAILED -> EpisodeDownloadState.FAILED
        DownloadStatus.CANCELED -> null
    }

    /**
     * Keadaan unduhan per id episode. Bila sebuah episode punya beberapa task: yang SELESAI menang
     * (yang terbaru bila lebih dari satu), selain itu task terbaru (id terbesar) yang tidak dibatalkan.
     * Persen hanya bermakna saat mengunduh atau dijeda.
     */
    fun downloads(tasks: List<DownloadTaskEntity>): Map<String, EpisodeDownload> {
        val result = HashMap<String, EpisodeDownload>()
        for ((episodeId, group) in tasks.filter { it.status != DownloadStatus.CANCELED }.groupBy { it.episodeId }) {
            val completed = group.filter { it.status == DownloadStatus.COMPLETED }.maxByOrNull { it.id }
            val chosen = completed ?: group.maxByOrNull { it.id } ?: continue
            val state = stateOf(chosen.status) ?: continue
            val percent = if (state == EpisodeDownloadState.DOWNLOADING || state == EpisodeDownloadState.PAUSED) {
                TaskMappers.percentOf(chosen.bytesDone, chosen.bytesTotal)
            } else {
                0
            }
            result[episodeId] = EpisodeDownload(state, percent, if (state == EpisodeDownloadState.COMPLETED) chosen.finalUri else null)
        }
        return result
    }

    fun episode(row: LibraryEpisodeEntity, download: EpisodeDownload?): Episode {
        val d = download ?: NONE
        return Episode(
            id = EpisodeId(row.episodeId),
            seriesId = SeriesId(row.seriesId),
            number = row.number,
            title = row.title,
            uploadedAtMillis = row.uploadedAtMillis,
            summary = row.summary,
            thumbnailUrl = row.thumbnailUrl,
            isWatched = row.watched,
            isBookmarked = row.bookmarked,
            watchedPositionMs = row.positionMs,
            durationMs = row.durationMs,
            downloadState = d.state,
            downloadPercent = d.percent,
            localUri = d.localUri,
        )
    }

    private fun titleKey(e: Episode): String = (e.title?.takeIf { it.isNotBlank() } ?: "Episode ${e.number}").lowercase()

    /** Daftar episode setelah disaring dan diurutkan sesuai pilihan lembar Filter/Urutkan. */
    fun episodes(rows: List<LibraryEpisodeEntity>, downloads: Map<String, EpisodeDownload>, options: EpisodeListOptions): List<Episode> {
        val indexed = rows.map { it to episode(it, downloads[it.episodeId]) }
            .filter { (_, e) ->
                (!options.filterDownloaded || e.downloadState == EpisodeDownloadState.COMPLETED) &&
                    (!options.filterUnwatched || !e.isWatched) &&
                    (!options.filterBookmarked || e.isBookmarked)
            }
        val sorted = when (options.sortBy) {
            EpisodeSort.SOURCE -> indexed.sortedBy { it.first.sortIndex }
            EpisodeSort.NUMBER -> indexed.sortedWith(compareBy({ it.second.number }, { it.first.sortIndex }))
            EpisodeSort.UPLOAD_DATE -> indexed.sortedWith(compareBy({ it.second.uploadedAtMillis ?: 0L }, { it.first.sortIndex }))
            EpisodeSort.ALPHABETICAL -> indexed.sortedWith(compareBy({ titleKey(it.second) }, { it.first.sortIndex }))
        }.map { it.second }
        return if (options.descending) sorted.reversed() else sorted
    }

    /**
     * Baris yang berubah setelah menandai [ids] ditonton atau belum. Menandai tidak menyentuh Riwayat
     * (waktu terakhir ditonton tetap). Posisi dikembalikan ke 0 dan penanda "baru" dibersihkan saat ditandai ditonton.
     */
    fun withWatched(rows: List<LibraryEpisodeEntity>, ids: Set<String>, watched: Boolean): List<LibraryEpisodeEntity> =
        rows.filter { it.episodeId in ids }
            .map { it.copy(watched = watched, positionMs = 0L, isNew = if (watched) false else it.isNew) }
            .filter { new -> rows.first { it.episodeId == new.episodeId } != new }

    fun withBookmarked(rows: List<LibraryEpisodeEntity>, ids: Set<String>, bookmarked: Boolean): List<LibraryEpisodeEntity> =
        rows.filter { it.episodeId in ids && it.bookmarked != bookmarked }.map { it.copy(bookmarked = bookmarked) }

    /** Id semua episode bernomor LEBIH KECIL dari episode ini ("tandai sebelumnya"). Kosong bila episode tak ada. */
    fun idsBefore(rows: List<LibraryEpisodeEntity>, episodeId: String): Set<String> {
        val target = rows.firstOrNull { it.episodeId == episodeId } ?: return emptySet()
        return rows.filter { it.number < target.number }.mapTo(HashSet()) { it.episodeId }
    }

    /** Id semua episode bernomor LEBIH BESAR dari episode ini ("tandai sesudahnya"). */
    fun idsAfter(rows: List<LibraryEpisodeEntity>, episodeId: String): Set<String> {
        val target = rows.firstOrNull { it.episodeId == episodeId } ?: return emptySet()
        return rows.filter { it.number > target.number }.mapTo(HashSet()) { it.episodeId }
    }

    fun resumeTarget(rows: List<LibraryEpisodeEntity>): ResumeTarget = ResumeTargetCalculator.calculate(
        rows.map { EpisodeProgress(EpisodeId(it.episodeId), it.number, it.watched, it.positionMs, it.lastWatchedAtMillis) },
    )
}
