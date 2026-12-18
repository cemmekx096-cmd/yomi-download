// app/src/test/java/id/yomi/app/library/UpdatesBuilderTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class UpdatesBuilderTest {
    private val zone = TimeZone.getTimeZone("Asia/Jakarta")

    // 2026-12-17 00:00 WIB
    private val day17 = 1_797_440_400_000L
    private val hour = 3_600_000L

    private fun row(series: String, ep: Int, at: Long, title: String = series) =
        UpdateRow(series, title, "http://c/$series.jpg", "k/$series-$ep", ep.toFloat(), at)

    @Test fun episodesOfSameSeriesSameDayBecomeOneItem() {
        val groups = UpdatesBuilder.build(
            listOf(row("a", 10, day17 + hour), row("a", 12, day17 + 3 * hour), row("a", 11, day17 + 2 * hour)),
            zone,
        )
        val item = groups.single().items.single()
        assertEquals(3, item.newCount)
        assertEquals(12f, item.latestNumber, 0f)
        assertEquals(day17 + 3 * hour, item.foundAtMillis)
    }

    @Test fun latestNumberIsTheLargestNotTheNewestFound() {
        val item = UpdatesBuilder.build(listOf(row("a", 12, day17 + hour), row("a", 5, day17 + 5 * hour)), zone)
            .single().items.single()
        assertEquals(12f, item.latestNumber, 0f)
    }

    @Test fun sameSeriesOnTwoDaysGivesTwoItems() {
        val groups = UpdatesBuilder.build(listOf(row("a", 1, day17 - 5 * hour), row("a", 2, day17 + hour)), zone)
        assertEquals(2, groups.size)
        assertEquals(day17, groups[0].dayStartMillis)
        assertEquals(2f, groups[0].items.single().latestNumber, 0f)
        assertEquals(1f, groups[1].items.single().latestNumber, 0f)
    }

    @Test fun daysNewestFirstAndItemsNewestFirst() {
        val groups = UpdatesBuilder.build(
            listOf(row("x", 1, day17 + hour), row("y", 1, day17 + 4 * hour), row("z", 1, day17 - hour)),
            zone,
        )
        assertEquals(listOf("y", "x"), groups[0].items.map { it.seriesId })
        assertEquals(listOf("z"), groups[1].items.map { it.seriesId })
    }

    @Test fun duplicateEpisodeRowsCountOnce() {
        val r = row("a", 3, day17 + hour)
        val item = UpdatesBuilder.build(listOf(r, r), zone).single().items.single()
        assertEquals(1, item.newCount)
    }

    @Test fun rowsWithoutTimeAreDropped() {
        assertTrue(UpdatesBuilder.build(listOf(row("a", 1, 0), row("b", 1, -3)), zone).isEmpty())
    }

    @Test fun emptyInputGivesEmptyList() {
        assertTrue(UpdatesBuilder.build(emptyList(), zone).isEmpty())
    }

    @Test fun totalNewSumsEveryItem() {
        val groups = UpdatesBuilder.build(
            listOf(row("a", 1, day17 + hour), row("a", 2, day17 + hour), row("b", 1, day17 - hour)),
            zone,
        )
        assertEquals(3, UpdatesBuilder.totalNew(groups))
        assertEquals(0, UpdatesBuilder.totalNew(emptyList()))
    }

    @Test fun titleAndCoverComeFromTheNewestRow() {
        val item = UpdatesBuilder.build(listOf(row("a", 1, day17 + hour, "Judul"), row("a", 2, day17 + 2 * hour, "Judul")), zone)
            .single().items.single()
        assertEquals("Judul", item.title)
        assertEquals("http://c/a.jpg", item.coverUrl)
    }
}
