// app/src/main/java/id/yomi/app/library/EpisodeSync.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.player.WatchProgress

/** Data satu episode dari sumber (bentuk SEpisode) dalam tipe sederhana agar bisa dites tanpa Android. */
data class SourceEpisodeData(
    val url: String,
    val name: String,
    /** Nomor dari sumber; nilai nol atau negatif berarti tidak diketahui. */
    val number: Float,
    /** Waktu unggah (ms); nol berarti tidak diketahui. */
    val uploadedAtMillis: Long,
)

/** Menggabungkan daftar episode dari sumber dengan baris yang sudah tersimpan. Murni. */
object EpisodeSync {

    /** Jumlah episode yang baru ditemukan (belum ada di [existing]) dan ditandai baru di hasil [merged]. */
    fun newCount(existing: List<LibraryEpisodeEntity>, merged: List<LibraryEpisodeEntity>): Int {
        val known = existing.mapTo(HashSet()) { it.episodeId }
        return merged.count { it.isNew && it.episodeId !in known }
    }

    /** Id episode di pustaka; sama dengan id unduhan dan kunci catatan tontonan ("<kunci sumber>/<url>"). */
    fun episodeId(sourceKey: String, url: String): String = EpisodeKey.compose(sourceKey, url)

    /**
     * Baris yang harus disimpan (upsert). Status milik pengguna pada baris lama dipertahankan; judul, nomor,
     * waktu unggah, dan urutan mengikuti sumber. Episode yang hilang dari sumber dibiarkan di database.
     * Episode baru ditandai "baru" kecuali pada sinkronisasi pertama. Baris yang belum pernah ditonton
     * di pustaka diisi dari catatan lama lewat [legacy] (sekali jalan, tanpa menimpa data yang sudah ada).
     */
    fun merge(
        seriesId: String,
        sourceKey: String,
        existing: List<LibraryEpisodeEntity>,
        fetched: List<SourceEpisodeData>,
        now: Long,
        legacy: (episodeId: String) -> WatchProgress?,
    ): List<LibraryEpisodeEntity> {
        val unique = fetched.distinctBy { it.url }
        val ids = unique.map { episodeId(sourceKey, it.url) }
        val diff = EpisodeDiff.compute(existing.map { EpisodeId(it.episodeId) }, ids.map { EpisodeId(it) })
        val newIds = diff.newForUser.map { it.value }.toHashSet()
        val oldById = existing.associateBy { it.episodeId }

        return unique.mapIndexed { index, ep ->
            val id = ids[index]
            val number = EpisodeNumbers.resolve(ep.number, ep.name, index)
            val title = ep.name.trim().ifEmpty { null }
            val old = oldById[id]
            val base = if (old != null) {
                old.copy(
                    number = number,
                    title = title,
                    uploadedAtMillis = ep.uploadedAtMillis.takeIf { it > 0L } ?: old.uploadedAtMillis,
                    sortIndex = index,
                )
            } else {
                LibraryEpisodeEntity(
                    episodeId = id,
                    seriesId = seriesId,
                    number = number,
                    title = title,
                    uploadedAtMillis = ep.uploadedAtMillis.takeIf { it > 0L },
                    sortIndex = index,
                    firstSeenAtMillis = now,
                    isNew = id in newIds,
                )
            }
            if (base.lastWatchedAtMillis == 0L && !base.watched) {
                legacy(id)?.let { WatchRecorder.record(base, it, incognito = false) } ?: base
            } else {
                base
            }
        }
    }
}
