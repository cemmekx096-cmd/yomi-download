// app/src/main/java/id/yomi/app/stats/StatsCalculator.kt
package id.yomi.app.stats

import id.yomi.app.contract.AppStats

/**
 * Menyusun [AppStats] dari baris mentah dua database. Murni.
 *
 * Cakupan: "pustaka" dan "ikut pembaruan" hanya anime yang disukai; selebihnya (episode, waktu tonton,
 * tamat, sedang ditonton) mencakup semua anime yang tersimpan, termasuk yang pernah ditonton tapi
 * tidak disukai. Kecepatan rata-rata adalah PERKIRAAN: waktu dihitung sejak tugas dibuat, jadi
 * antrean ikut terhitung (mesin belum mencatat jam mulai).
 */
object StatsCalculator {
    private const val SOURCE = "SOURCE"
    private const val LOCAL = "LOCAL"
    private const val COMPLETED = "COMPLETED"
    private const val FAILED = "FAILED"

    fun compute(series: List<SeriesStatsRow>, downloads: List<DownloadStatsRow>): AppStats {
        fun SeriesStatsRow.isFinished() = episodeCount > 0 && watchedCount >= episodeCount
        fun SeriesStatsRow.isStarted() = !isFinished() && (watchedCount > 0 || partialCount > 0)

        val done = downloads.filter { it.status == COMPLETED }
        return AppStats(
            librarySize = series.count { it.isFavorite },
            watchedDurationMs = series.sumOf { it.watchedMs.coerceAtLeast(0L) },
            completedSeries = series.count { it.isFinished() },
            inGlobalUpdate = series.count { it.isFavorite && it.origin == SOURCE },
            startedSeries = series.count { it.isStarted() },
            localSeries = series.count { it.origin == LOCAL },
            totalEpisodes = series.sumOf { it.episodeCount },
            watchedEpisodes = series.sumOf { it.watchedCount },
            downloadedEpisodes = done.map { it.episodeId }.toSet().size,
            downloadedBytes = done.sumOf { it.bytesDone.coerceAtLeast(0L) },
            completedDownloads = done.size,
            failedDownloads = downloads.count { it.status == FAILED },
            averageSpeedBytesPerSec = averageSpeed(done),
        )
    }

    /** Total byte dibagi total detik dari tugas yang punya waktu valid; 0 bila tak ada satu pun. */
    private fun averageSpeed(done: List<DownloadStatsRow>): Long {
        var bytes = 0L
        var millis = 0L
        for (d in done) {
            val end = d.completedAtMillis ?: continue
            val span = end - d.createdAtMillis
            if (span <= 0L || d.bytesDone <= 0L) continue
            bytes += d.bytesDone
            millis += span
        }
        if (millis <= 0L) return 0L
        return bytes * 1000L / millis
    }
}
