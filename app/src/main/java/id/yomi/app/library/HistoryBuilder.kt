// app/src/main/java/id/yomi/app/library/HistoryBuilder.kt
package id.yomi.app.library

import id.yomi.app.contract.DatedGroup
import java.util.TimeZone

/**
 * Menyusun Riwayat: satu entri per anime (episode terakhir ditonton), dikelompokkan per hari.
 * Baris tanpa waktu tonton dibuang oleh [DayGrouping]. Murni.
 */
object HistoryBuilder {

    fun build(rows: List<HistoryRow>, zone: TimeZone = TimeZone.getDefault()): List<DatedGroup<HistoryItem>> {
        val latestPerSeries = rows
            .groupBy { it.seriesId }
            .values
            .map { list -> list.maxByOrNull { it.lastWatchedAtMillis }!! }
            .map {
                HistoryItem(
                    seriesId = it.seriesId,
                    title = it.title,
                    coverUrl = it.coverUrl,
                    episodeNumber = it.number,
                    positionMs = it.positionMs,
                    watched = it.watched,
                    watchedAtMillis = it.lastWatchedAtMillis,
                )
            }
        return DayGrouping.group(latestPerSeries, { it.watchedAtMillis }, zone)
    }
}
