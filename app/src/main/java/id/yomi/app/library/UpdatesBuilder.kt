// app/src/main/java/id/yomi/app/library/UpdatesBuilder.kt
package id.yomi.app.library

import id.yomi.app.contract.DatedGroup
import java.util.TimeZone

/**
 * Menyusun tab Diperbarui: episode baru dikumpulkan per anime per hari (satu entri berisi jumlah dan
 * nomor terbaru), lalu dikelompokkan per hari dengan yang terbaru di atas. Murni.
 */
object UpdatesBuilder {

    fun build(rows: List<UpdateRow>, zone: TimeZone = TimeZone.getDefault()): List<DatedGroup<UpdateItem>> {
        val perSeriesPerDay = rows
            .groupBy { it.seriesId to DayGrouping.dayStart(it.firstSeenAtMillis, zone) }
            .values
            .map { list ->
                val latest = list.maxByOrNull { it.firstSeenAtMillis }!!
                UpdateItem(
                    seriesId = latest.seriesId,
                    title = latest.title,
                    coverUrl = latest.coverUrl,
                    newCount = list.distinctBy { it.episodeId }.size,
                    latestNumber = list.maxOf { it.number },
                    foundAtMillis = latest.firstSeenAtMillis,
                )
            }
        return DayGrouping.group(perSeriesPerDay, { it.foundAtMillis }, zone)
    }

    /** Jumlah seluruh episode baru di [groups]. */
    fun totalNew(groups: List<DatedGroup<UpdateItem>>): Int = groups.sumOf { g -> g.items.sumOf { it.newCount } }
}
