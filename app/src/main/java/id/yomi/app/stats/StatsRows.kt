// app/src/main/java/id/yomi/app/stats/StatsRows.kt
package id.yomi.app.stats

/**
 * Hasil ringkas per anime dari database pustaka (satu baris per anime, sudah dijumlah di SQL).
 * Nama kolom di sini harus sama dengan alias di LibraryDao.observeStatsRows.
 */
data class SeriesStatsRow(
    val seriesId: String,
    /** Nama SeriesOrigin: "SOURCE" atau "LOCAL". */
    val origin: String,
    val isFavorite: Boolean,
    val episodeCount: Int,
    val watchedCount: Int,
    /** Episode yang belum tuntas tapi sudah punya posisi tonton. */
    val partialCount: Int,
    /** Tuntas dihitung sepanjang durasinya, belum tuntas sebatas posisinya. */
    val watchedMs: Long,
)

/** Satu unduhan yang sudah selesai atau gagal, dari database unduhan. */
data class DownloadStatsRow(
    val episodeId: String,
    /** Nama DownloadStatus: "COMPLETED" atau "FAILED". */
    val status: String,
    val bytesDone: Long,
    val createdAtMillis: Long,
    val completedAtMillis: Long?,
)
