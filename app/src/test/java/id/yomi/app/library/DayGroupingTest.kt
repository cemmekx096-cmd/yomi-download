// app/src/test/java/id/yomi/app/library/DayGroupingTest.kt
package id.yomi.app.library

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayGroupingTest {
    private val jakarta = TimeZone.getTimeZone("Asia/Jakarta") // UTC+7 tetap
    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 86_400_000L

    // 2026-12-10 00:00 UTC
    private val d10 = 1_796_860_800_000L

    @Test fun dayStartUtc() {
        assertEquals(d10, DayGrouping.dayStart(d10 + 5 * 3_600_000L, utc))
        assertEquals(d10, DayGrouping.dayStart(d10, utc))
        assertEquals(d10, DayGrouping.dayStart(d10 + day - 1, utc))
    }

    @Test fun dayStartJakartaIsSevenHoursEarlierThanUtcMidnight() {
        // 2026-12-10 18:00 UTC = 2026-12-11 01:00 WIB -> awal hari WIB = 2026-12-10 17:00 UTC
        val t = d10 + 18 * 3_600_000L
        assertEquals(d10 + 17 * 3_600_000L, DayGrouping.dayStart(t, jakarta))
        // 2026-12-10 16:00 UTC = 23:00 WIB tanggal 10 -> awal hari = 2026-12-09 17:00 UTC
        assertEquals(d10 - 7 * 3_600_000L, DayGrouping.dayStart(d10 + 16 * 3_600_000L, jakarta))
    }

    @Test fun dayStartAcrossDaylightSavingChange() {
        val ny = TimeZone.getTimeZone("America/New_York")
        // 8 Maret 2026: jam maju. Tengah malam masih EST (05:00 UTC); sore sudah EDT.
        assertEquals(1_772_946_000_000L, DayGrouping.dayStart(1_772_996_400_000L, ny))
        // 9 Maret 2026 dimulai 04:00 UTC (EDT)
        assertEquals(1_773_028_800_000L, DayGrouping.dayStart(1_773_028_800_000L + 3_600_000L, ny))
        // 1 November 2026: jam mundur. Tengah malam masih EDT (04:00 UTC); sore sudah EST.
        assertEquals(1_793_505_600_000L, DayGrouping.dayStart(1_793_563_200_000L, ny))
    }

    @Test fun groupsNewestDayFirstAndNewestItemFirst() {
        val items = listOf("a" to d10 + 1000, "b" to d10 + day + 5000, "c" to d10 + 9000, "d" to d10 + day + 100)
        val g = DayGrouping.group(items, { it.second }, utc)
        assertEquals(listOf(d10 + day, d10), g.map { it.dayStartMillis })
        assertEquals(listOf("b", "d"), g[0].items.map { it.first })
        assertEquals(listOf("c", "a"), g[1].items.map { it.first })
    }

    @Test fun itemsWithoutTimeAreDropped() {
        val items = listOf("a" to 0L, "b" to -5L, "c" to (d10 + 1))
        val g = DayGrouping.group(items, { it.second }, utc)
        assertEquals(1, g.size)
        assertEquals("c", g[0].items.single().first)
        val nulls = DayGrouping.group(listOf("x"), { null }, utc)
        assertTrue(nulls.isEmpty())
    }

    @Test fun emptyInput() {
        assertTrue(DayGrouping.group(emptyList<Long>(), { it }, utc).isEmpty())
    }

    @Test fun sameInstantDifferentZonesCanLandInDifferentDays() {
        val t = d10 + 20 * 3_600_000L // 20:00 UTC = 03:00 WIB hari berikutnya
        assertEquals(d10, DayGrouping.dayStart(t, utc))
        assertEquals(d10 + 17 * 3_600_000L, DayGrouping.dayStart(t, jakarta))
    }
}
