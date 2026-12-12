// app/src/main/java/id/yomi/app/library/DayGrouping.kt
package id.yomi.app.library

import id.yomi.app.contract.DatedGroup
import java.util.TimeZone

/**
 * Mengelompokkan item per hari lokal untuk Riwayat dan Diperbarui. Murni (tanpa java.time, karena minSdk 24).
 * Hari terbaru di atas; di dalam satu hari urutan terbaru dulu. Item tanpa waktu (null atau <= 0) dibuang.
 */
object DayGrouping {
    private const val DAY_MS = 86_400_000L

    /** Awal hari lokal (00:00) yang memuat [millis], dalam epoch millis. */
    fun dayStart(millis: Long, zone: TimeZone): Long {
        val local = millis + zone.getOffset(millis)
        val localStart = local - Math.floorMod(local, DAY_MS)
        // Offset diambil di titik awal hari (bukan di [millis]) agar benar pada hari pergantian jam musim.
        // Zona yang berganti jam tepat tengah malam bisa meleset satu jam; diabaikan.
        return localStart - zone.getOffset(localStart)
    }

    fun <T> group(items: List<T>, timeOf: (T) -> Long?, zone: TimeZone = TimeZone.getDefault()): List<DatedGroup<T>> {
        val dated = items.mapNotNull { item ->
            val t = timeOf(item)
            if (t == null || t <= 0L) null else Triple(dayStart(t, zone), t, item)
        }
        return dated
            .groupBy { it.first }
            .toSortedMap(compareByDescending { it })
            .map { (day, list) -> DatedGroup(day, list.sortedByDescending { it.second }.map { it.third }) }
    }
}
