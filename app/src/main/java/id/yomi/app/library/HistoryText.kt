// app/src/main/java/id/yomi/app/library/HistoryText.kt
package id.yomi.app.library

import id.yomi.app.player.ClockFormat
import java.util.Calendar
import java.util.TimeZone

/** Teks tampilan Riwayat. Murni. */
object HistoryText {
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    /** "Episode 5 · 12:03" (sedang ditonton), "Episode 5 · selesai", atau "Episode 5". */
    fun line(item: HistoryItem): String {
        val head = "Episode ${DetailProgress.formatNumber(item.episodeNumber)}"
        return when {
            item.watched && item.positionMs <= 0L -> "$head · selesai"
            item.positionMs > 0L -> "$head · ${ClockFormat.format(item.positionMs)}"
            else -> head
        }
    }

    /** Jam dan menit lokal, "07:05". */
    fun time(millis: Long, zone: TimeZone): String {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    /** "Hari ini", "Kemarin", atau "5 Des 2026". [dayStartMillis] dan [nowMillis] dalam epoch millis. */
    fun dayLabel(dayStartMillis: Long, nowMillis: Long, zone: TimeZone): String {
        val todayStart = DayGrouping.dayStart(nowMillis, zone)
        if (dayStartMillis == todayStart) return "Hari ini"
        if (dayStartMillis == DayGrouping.dayStart(todayStart - 1L, zone)) return "Kemarin"
        val c = Calendar.getInstance(zone).apply { timeInMillis = dayStartMillis + 12 * 3_600_000L }
        return "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
    }
}
