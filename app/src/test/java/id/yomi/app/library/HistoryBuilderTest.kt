// app/src/test/java/id/yomi/app/library/HistoryBuilderTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class HistoryBuilderTest {
    private val zone = TimeZone.getTimeZone("Asia/Jakarta")

    // 2026-12-17 00:00 WIB = 2026-12-16 17:00 UTC
    private val day17 = 1_797_440_400_000L
    private val hour = 3_600_000L

    private fun row(series: String, ep: Int, at: Long, pos: Long = 0, watched: Boolean = false, title: String = series) =
        HistoryRow(series, title, "http://c/$series.jpg", "k/$series-$ep", ep.toFloat(), pos, watched, at)

    @Test fun oneEntryPerSeriesWithLatestEpisode() {
        val groups = HistoryBuilder.build(
            listOf(row("a", 1, day17 + hour, watched = true), row("a", 2, day17 + 3 * hour, pos = 60_000)),
            zone,
        )
        val item = groups.single().items.single()
        assertEquals(2f, item.episodeNumber, 0f)
        assertEquals(60_000L, item.positionMs)
        assertEquals(day17 + 3 * hour, item.watchedAtMillis)
    }

    @Test fun groupsByLocalDayNewestFirst() {
        val groups = HistoryBuilder.build(
            listOf(
                row("old", 1, day17 - 5 * hour),
                row("new", 1, day17 + 2 * hour),
                row("mid", 1, day17 + 5 * hour),
            ),
            zone,
        )
        assertEquals(2, groups.size)
        assertEquals(day17, groups[0].dayStartMillis)
        assertEquals(listOf("mid", "new"), groups[0].items.map { it.seriesId })
        assertEquals(listOf("old"), groups[1].items.map { it.seriesId })
    }

    @Test fun rowsWithoutWatchTimeAreIgnored() {
        assertTrue(HistoryBuilder.build(listOf(row("a", 1, 0), row("b", 1, -5)), zone).isEmpty())
    }

    @Test fun emptyInputGivesEmptyList() {
        assertTrue(HistoryBuilder.build(emptyList(), zone).isEmpty())
    }

    @Test fun midnightBoundaryUsesLocalDay() {
        val justBefore = day17 - 1000
        val groups = HistoryBuilder.build(listOf(row("a", 1, justBefore), row("b", 1, day17)), zone)
        assertEquals(2, groups.size)
        assertEquals(listOf("b"), groups[0].items.map { it.seriesId })
    }

    @Test fun olderRowOfSameSeriesDoesNotWinEvenIfListedLast() {
        val groups = HistoryBuilder.build(
            listOf(row("a", 5, day17 + 9 * hour), row("a", 1, day17 + hour)),
            zone,
        )
        assertEquals(5f, groups.single().items.single().episodeNumber, 0f)
    }
}

