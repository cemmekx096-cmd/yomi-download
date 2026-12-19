// app/src/test/java/id/yomi/app/stats/StatsCalculatorTest.kt
package id.yomi.app.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalculatorTest {

    private fun s(
        id: String = "a",
        origin: String = "SOURCE",
        fav: Boolean = true,
        eps: Int = 10,
        watched: Int = 0,
        partial: Int = 0,
        ms: Long = 0,
    ) = SeriesStatsRow(id, origin, fav, eps, watched, partial, ms)

    private fun d(ep: String, status: String = "COMPLETED", bytes: Long = 1000, created: Long = 0, done: Long? = 1000) =
        DownloadStatsRow(ep, status, bytes, created, done)

    @Test fun emptyInputGivesZeros() {
        val r = StatsCalculator.compute(emptyList(), emptyList())
        assertEquals(0, r.librarySize)
        assertEquals(0L, r.watchedDurationMs)
        assertEquals(0, r.totalEpisodes)
        assertEquals(0L, r.averageSpeedBytesPerSec)
    }

    @Test fun librarySizeCountsFavoritesOnly() {
        val r = StatsCalculator.compute(listOf(s("a"), s("b", fav = false), s("c")), emptyList())
        assertEquals(2, r.librarySize)
    }

    @Test fun inGlobalUpdateIsFavoriteSourceSeries() {
        val r = StatsCalculator.compute(
            listOf(s("a"), s("b", fav = false), s("c", origin = "LOCAL")),
            emptyList(),
        )
        assertEquals(1, r.inGlobalUpdate)
    }

    @Test fun completedNeedsEpisodesAndAllWatched() {
        val r = StatsCalculator.compute(
            listOf(s("a", eps = 5, watched = 5), s("b", eps = 0, watched = 0), s("c", eps = 5, watched = 4)),
            emptyList(),
        )
        assertEquals(1, r.completedSeries)
    }

    @Test fun startedMeansSomeProgressButNotFinished() {
        val r = StatsCalculator.compute(
            listOf(
                s("a", eps = 5, watched = 2),
                s("b", eps = 5, watched = 0, partial = 1),
                s("c", eps = 5, watched = 5),
                s("d", eps = 5),
            ),
            emptyList(),
        )
        assertEquals(2, r.startedSeries)
        assertEquals(1, r.completedSeries)
    }

    @Test fun nonFavoriteWatchingStillCountsForTimeAndEpisodes() {
        val r = StatsCalculator.compute(listOf(s("a", fav = false, eps = 12, watched = 3, ms = 7_200_000)), emptyList())
        assertEquals(0, r.librarySize)
        assertEquals(7_200_000L, r.watchedDurationMs)
        assertEquals(12, r.totalEpisodes)
        assertEquals(3, r.watchedEpisodes)
    }

    @Test fun localSeriesCounted() {
        assertEquals(2, StatsCalculator.compute(listOf(s("a", origin = "LOCAL"), s("b", origin = "LOCAL"), s("c")), emptyList()).localSeries)
    }

    @Test fun negativeWatchTimeIsIgnored() {
        assertEquals(500L, StatsCalculator.compute(listOf(s("a", ms = 500), s("b", ms = -9000)), emptyList()).watchedDurationMs)
    }

    @Test fun downloadCountsAndBytes() {
        val r = StatsCalculator.compute(
            emptyList(),
            listOf(d("e1", bytes = 100), d("e2", bytes = 200), d("e3", "FAILED", bytes = 50)),
        )
        assertEquals(2, r.completedDownloads)
        assertEquals(1, r.failedDownloads)
        assertEquals(300L, r.downloadedBytes)
    }

    @Test fun downloadedEpisodesAreDistinct() {
        val r = StatsCalculator.compute(emptyList(), listOf(d("e1"), d("e1"), d("e2")))
        assertEquals(3, r.completedDownloads)
        assertEquals(2, r.downloadedEpisodes)
    }

    @Test fun failedDownloadsDoNotAddBytesOrEpisodes() {
        val r = StatsCalculator.compute(emptyList(), listOf(d("e1", "FAILED", bytes = 999)))
        assertEquals(0L, r.downloadedBytes)
        assertEquals(0, r.downloadedEpisodes)
    }

    @Test fun averageSpeedIsTotalBytesOverTotalTime() {
        // 1000 B dalam 1 dtk dan 3000 B dalam 3 dtk: 4000 B / 4 dtk = 1000 B/dtk.
        val r = StatsCalculator.compute(
            emptyList(),
            listOf(d("a", bytes = 1000, created = 0, done = 1000), d("b", bytes = 3000, created = 5000, done = 8000)),
        )
        assertEquals(1000L, r.averageSpeedBytesPerSec)
    }

    @Test fun averageSpeedIsWeightedNotMeanOfSpeeds() {
        // 1000 B/dtk (1 dtk) dan 100 B/dtk (10 dtk): berbobot = 2000/11 = 181, rata-rata biasa = 550.
        val r = StatsCalculator.compute(
            emptyList(),
            listOf(d("a", bytes = 1000, created = 0, done = 1000), d("b", bytes = 1000, created = 0, done = 10_000)),
        )
        assertEquals(181L, r.averageSpeedBytesPerSec)
    }

    @Test fun averageSpeedSkipsRowsWithoutValidTime() {
        val r = StatsCalculator.compute(
            emptyList(),
            listOf(
                d("a", bytes = 2000, created = 0, done = 2000),
                d("b", bytes = 9999, created = 100, done = null),
                d("c", bytes = 9999, created = 500, done = 500),
                d("d", bytes = 9999, created = 900, done = 100),
                d("e", bytes = 0, created = 0, done = 5000),
            ),
        )
        assertEquals(1000L, r.averageSpeedBytesPerSec)
    }

    @Test fun averageSpeedZeroWhenNoUsableRows() {
        assertEquals(0L, StatsCalculator.compute(emptyList(), listOf(d("a", done = null))).averageSpeedBytesPerSec)
    }
}
