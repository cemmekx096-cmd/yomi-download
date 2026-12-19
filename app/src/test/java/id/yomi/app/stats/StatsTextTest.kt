// app/src/test/java/id/yomi/app/stats/StatsTextTest.kt
package id.yomi.app.stats

import id.yomi.app.contract.AppStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTextTest {
    private val zero = AppStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)

    @Test fun durationUnits() {
        assertEquals("0 mnt", StatsText.duration(0))
        assertEquals("0 mnt", StatsText.duration(59_999))
        assertEquals("1 mnt", StatsText.duration(60_000))
        assertEquals("45 mnt", StatsText.duration(45 * 60_000L))
        assertEquals("5 j", StatsText.duration(5 * 3_600_000L))
        assertEquals("12 j 30 mnt", StatsText.duration(12 * 3_600_000L + 30 * 60_000L))
        assertEquals("2 hari 3 j", StatsText.duration((2 * 24 + 3) * 3_600_000L + 59 * 60_000L))
        assertEquals("1 hari", StatsText.duration(24 * 3_600_000L))
        assertEquals("0 mnt", StatsText.duration(-5))
    }

    @Test fun ratioWithPercentRoundedDown() {
        assertEquals("12 dari 40 (30%)", StatsText.ratio(12, 40))
        assertEquals("1 dari 3 (33%)", StatsText.ratio(1, 3))
        assertEquals("3 dari 3 (100%)", StatsText.ratio(3, 3))
        assertEquals("0 dari 5 (0%)", StatsText.ratio(0, 5))
        assertEquals("0 dari 0", StatsText.ratio(0, 0))
    }

    @Test fun emptyDetection() {
        assertTrue(StatsText.isEmpty(zero))
        assertFalse(StatsText.isEmpty(zero.copy(librarySize = 1)))
        assertFalse(StatsText.isEmpty(zero.copy(totalEpisodes = 1)))
        assertFalse(StatsText.isEmpty(zero.copy(completedDownloads = 1)))
        assertFalse(StatsText.isEmpty(zero.copy(failedDownloads = 1)))
    }

    @Test fun sectionsLayoutAndValues() {
        val s = zero.copy(
            librarySize = 4, watchedDurationMs = 3_600_000, completedSeries = 1, inGlobalUpdate = 3,
            startedSeries = 2, localSeries = 0, totalEpisodes = 40, watchedEpisodes = 10, downloadedEpisodes = 5,
            downloadedBytes = 1536L * 1024, completedDownloads = 6, failedDownloads = 2, averageSpeedBytesPerSec = 2048,
        )
        val sections = StatsText.sections(s)
        assertEquals(listOf("Ringkasan", "Entri", "Episode", "Unduhan"), sections.map { it.title })
        val flat = sections.flatMap { it.rows }.associate { it.label to it.value }
        assertEquals("4", flat["Anime di pustaka"])
        assertEquals("1 j", flat["Waktu menonton"])
        assertEquals("3", flat["Ikut cek episode baru"])
        assertEquals("10 dari 40 (25%)", flat["Sudah ditonton"])
        assertEquals("1,5 MB", flat["Ukuran terunduh"])
        assertEquals("6", flat["Unduhan selesai"])
        assertEquals("2", flat["Unduhan gagal"])
        assertEquals("2,0 KB/s", flat["Kecepatan rata-rata (perkiraan)"])
        assertEquals(13, sections.sumOf { it.rows.size })
    }

    @Test fun unknownSpeedShowsDash() {
        val v = StatsText.sections(zero).flatMap { it.rows }.first { it.label.startsWith("Kecepatan") }.value
        assertEquals("—", v)
    }
}
