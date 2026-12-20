// app/src/main/java/id/yomi/app/local/LocalSync.kt
package id.yomi.app.local

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity

/** Menggabungkan hasil pindai folder lokal dengan isi pustaka. Murni. */
object LocalSync {

    /** Baris anime yang disimpan: status milik pengguna (suka, waktu ditambahkan) dipertahankan. */
    fun seriesRow(old: LibrarySeriesEntity?, data: LocalSeriesData, now: Long): LibrarySeriesEntity =
        (old ?: LibrarySeriesEntity(seriesId = data.seriesId, origin = "LOCAL", title = data.title, addedAtMillis = now)).copy(
            origin = "LOCAL",
            title = data.title,
            coverUrl = data.coverUri,
            folderName = data.title,
            totalEpisodes = data.episodes.size,
            lastRefreshAtMillis = now,
        )

    /**
     * Baris episode yang disimpan: tonton (ditonton, posisi, waktu) dipertahankan; judul, nomor, dan
     * urutan mengikuti file. Episode lokal tidak pernah ditandai "baru".
     */
    fun episodeRows(
        seriesId: String,
        existing: List<LibraryEpisodeEntity>,
        data: LocalSeriesData,
        now: Long,
    ): List<LibraryEpisodeEntity> {
        val old = existing.associateBy { it.episodeId }
        return data.episodes.map { e ->
            val prev = old[e.episodeId]
            (prev ?: LibraryEpisodeEntity(episodeId = e.episodeId, seriesId = seriesId, number = e.number, firstSeenAtMillis = now)).copy(
                number = e.number,
                title = e.title,
                sortIndex = e.sortIndex,
                uploadedAtMillis = e.modifiedAtMillis.takeIf { it > 0L },
                isNew = false,
            )
        }
    }

    /** Id episode di pustaka yang filenya sudah tidak ada. */
    fun removedEpisodeIds(existing: List<LibraryEpisodeEntity>, data: LocalSeriesData): List<String> {
        val keep = data.episodes.mapTo(HashSet()) { it.episodeId }
        return existing.map { it.episodeId }.filter { it !in keep }
    }

    /**
     * Anime lokal di pustaka yang foldernya sudah tidak ada. Bila hasil pindai kosong sama sekali tidak
     * ada yang dihapus: lebih mungkin folder tidak terbaca (izin dicabut, penyimpanan dilepas) daripada
     * semua anime benar-benar dihapus.
     */
    fun staleSeriesIds(existingLocalIds: Set<String>, scanned: List<LocalSeriesData>): Set<String> {
        if (scanned.isEmpty()) return emptySet()
        val present = scanned.mapTo(HashSet()) { it.seriesId }
        return existingLocalIds.filterTo(HashSet()) { it !in present }
    }
}
