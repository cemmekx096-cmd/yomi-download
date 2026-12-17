// app/src/main/java/id/yomi/app/library/HistoryModels.kt
package id.yomi.app.library

/** Satu baris hasil query Riwayat: satu episode yang pernah ditonton beserta anime-nya. */
data class HistoryRow(
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val episodeId: String,
    val number: Float,
    val positionMs: Long,
    val watched: Boolean,
    val lastWatchedAtMillis: Long,
)

/** Satu entri Riwayat: satu anime, dengan episode yang paling akhir ditonton. */
data class HistoryItem(
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val episodeNumber: Float,
    val positionMs: Long,
    val watched: Boolean,
    val watchedAtMillis: Long,
)
