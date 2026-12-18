// app/src/test/java/id/yomi/app/library/UpdatesTextTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatesTextTest {
    private fun item(count: Int, latest: Float) = UpdateItem("a", "A", null, count, latest, 1L)

    @Test fun singleNewEpisode() {
        assertEquals("Episode 12 baru", UpdatesText.line(item(1, 12f)))
    }

    @Test fun severalNewEpisodes() {
        assertEquals("3 episode baru (sampai Episode 12)", UpdatesText.line(item(3, 12f)))
    }

    @Test fun twoNewEpisodesUsesPluralForm() {
        assertEquals("2 episode baru (sampai Episode 8)", UpdatesText.line(item(2, 8f)))
    }

    @Test fun fractionalNumberKeepsDecimal() {
        assertEquals("Episode 5.5 baru", UpdatesText.line(item(1, 5.5f)))
    }

    @Test fun summaryWithNewEpisodes() {
        assertEquals("4 episode baru ditemukan · 10 diperiksa", UpdatesText.summary(UpdateReport(checked = 10, newEpisodes = 4)))
    }

    @Test fun summaryWithoutNewEpisodes() {
        assertEquals("Tidak ada episode baru · 7 diperiksa", UpdatesText.summary(UpdateReport(checked = 7)))
    }

    @Test fun summaryMentionsFailuresAndSkips() {
        assertEquals(
            "Tidak ada episode baru · 5 diperiksa, 2 gagal, 1 dilewati",
            UpdatesText.summary(UpdateReport(checked = 5, failed = 2, skipped = 1)),
        )
    }

    @Test fun summaryWhenNothingToCheck() {
        assertEquals("Belum ada anime yang disukai", UpdatesText.summary(UpdateReport()))
    }

    @Test fun onlyFailuresIsNotReportedAsNoFavorites() {
        assertEquals("Tidak ada episode baru · 3 gagal", UpdatesText.summary(UpdateReport(failed = 3)))
    }

    @Test fun reportsAdd() {
        assertEquals(
            UpdateReport(3, 4, 1, 2),
            UpdateReport(1, 1, 0, 2) + UpdateReport(2, 3, 1, 0),
        )
    }
}
