// app/src/main/java/id/yomi/app/adapter/EpisodeSelection.kt
package id.yomi.app.adapter

import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId

/** Aturan pilih-episode di dialog Unduh. Murni (tanpa Android). */
object EpisodeSelection {

    fun all(episodes: List<Episode>): Set<EpisodeId> = episodes.mapTo(LinkedHashSet()) { it.id }

    fun unwatched(episodes: List<Episode>): Set<EpisodeId> =
        episodes.filter { !it.isWatched }.mapTo(LinkedHashSet()) { it.id }

    /** Yang belum punya unduhan: tidak ada, atau sebelumnya gagal. Yang sedang antre/berjalan/selesai dilewati. */
    fun notDownloaded(episodes: List<Episode>): Set<EpisodeId> =
        episodes.filter { it.downloadState == EpisodeDownloadState.NONE || it.downloadState == EpisodeDownloadState.FAILED }
            .mapTo(LinkedHashSet()) { it.id }

    fun toggle(selected: Set<EpisodeId>, id: EpisodeId): Set<EpisodeId> =
        if (id in selected) selected - id else selected + id

    /** Pilihan menurut urutan nomor episode naik (nomor sama: urutan daftar), agar unduhan masuk antrean berurutan. */
    fun ordered(episodes: List<Episode>, selected: Set<EpisodeId>): List<EpisodeId> =
        episodes.filter { it.id in selected }.sortedBy { it.number }.map { it.id }
}
