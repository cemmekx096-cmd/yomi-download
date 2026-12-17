// app/src/test/java/id/yomi/app/library/HistoryTextTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class HistoryTextTest {
    private val zone = TimeZone.getTimeZone("Asia/Jakarta")
    private val day17 = 1_797_440_400_000L // 2026-12-17 00:00 WIB
    private val dayMs = 86_400_000L

    private fun item(number: Float = 5f, pos: Long = 0, watched: Boolean = false) =
        HistoryItem("k:a", "A", null, number, pos, watched, 1)

    @Test fun lineForInProgressShowsTime() {
        assertEquals("Episode 5 · 12:03", HistoryText.line(item(pos = 723_000)))
    }

    @Test fun lineForFinishedSaysSelesai() {
        assertEquals("Episode 5 · selesai", HistoryText.line(item(watched = true)))
    }

    @Test fun lineForWatchedButRewatchingShowsTime() {
        assertEquals("Episode 5 · 0:30", HistoryText.line(item(pos = 30_000, watched = true)))
    }

    @Test fun lineForPlainEpisodeAndDecimalNumber() {
        assertEquals("Episode 5", HistoryText.line(item()))
        assertEquals("Episode 3.5", HistoryText.line(item(number = 3.5f)))
    }

    @Test fun timeIsLocalAndZeroPadded() {
        assertEquals("00:00", HistoryText.time(day17, zone))
        assertEquals("07:05", HistoryText.time(day17 + 7 * 3_600_000L + 5 * 60_000L, zone))
        assertEquals("23:59", HistoryText.time(day17 + 23 * 3_600_000L + 59 * 60_000L, zone))
    }

    @Test fun dayLabelTodayAndYesterday() {
        val now = day17 + 10 * 3_600_000L
        assertEquals("Hari ini", HistoryText.dayLabel(day17, now, zone))
        assertEquals("Kemarin", HistoryText.dayLabel(day17 - dayMs, now, zone))
    }

    @Test fun futureDayIsNotCalledToday() {
        val now = day17 + 10 * 3_600_000L
        assertEquals("18 Des 2026", HistoryText.dayLabel(day17 + dayMs, now, zone))
    }

    @Test fun dayLabelOlderUsesIndonesianMonth() {
        val now = day17 + 10 * 3_600_000L
        assertEquals("15 Des 2026", HistoryText.dayLabel(day17 - 2 * dayMs, now, zone))
        assertEquals("1 Des 2026", HistoryText.dayLabel(day17 - 16 * dayMs, now, zone))
        assertEquals("17 Nov 2026", HistoryText.dayLabel(day17 - 30 * dayMs, now, zone))
        assertEquals("1 Jan 2026", HistoryText.dayLabel(day17 - 350 * dayMs, now, zone))
    }

    @Test fun dayLabelAcrossYearBoundary() {
        val now = day17 + 10 * 3_600_000L
        assertEquals("31 Mei 2026", HistoryText.dayLabel(day17 - 200 * dayMs, now, zone))
    }
}
