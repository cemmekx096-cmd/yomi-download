package id.yomi.app.contract

import kotlinx.coroutines.flow.Flow

data class AppStats(
    // Ringkasan
    val librarySize: Int,
    val watchedDurationMs: Long,
    val completedSeries: Int,
    // Entri
    val inGlobalUpdate: Int,
    val startedSeries: Int,
    val localSeries: Int,
    // Episode
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val downloadedEpisodes: Int,
    // Unduhan
    val downloadedBytes: Long,
    val completedDownloads: Int,
    val failedDownloads: Int,
    val averageSpeedBytesPerSec: Long,
)

interface StatsRepository {
    fun stats(): Flow<AppStats>
}
