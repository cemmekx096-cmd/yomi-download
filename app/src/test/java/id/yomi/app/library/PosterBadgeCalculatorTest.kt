// app/src/test/java/id/yomi/app/library/PosterBadgeCalculatorTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PosterBadgeCalculatorTest {
    private fun b(fav: Boolean = true, total: Int = 12, watched: Int = 0, new: Int = 0, dl: Int = 0, show: Boolean = true) =
        PosterBadgeCalculator.calculate(fav, total, watched, new, dl, show)

    @Test fun percentIsFlooredNotRounded() {
        assertEquals(66, b(total = 3, watched = 2).watchedPercent)
        assertEquals(8, b(total = 12, watched = 1).watchedPercent)
        assertEquals(99, b(total = 100, watched = 99).watchedPercent)
    }

    @Test fun completedOnlyWhenAllWatched() {
        assertTrue(b(total = 12, watched = 12).isCompleted)
        assertFalse(b(total = 12, watched = 11).isCompleted)
        assertEquals(100, b(total = 12, watched = 12).watchedPercent)
    }

    @Test fun zeroTotalHidesEverything() {
        val r = b(total = 0, watched = 0)
        assertEquals(0, r.watchedPercent)
        assertFalse(r.isCompleted)
    }

    @Test fun watchedBeyondTotalIsClamped() {
        val r = b(total = 5, watched = 9)
        assertEquals(100, r.watchedPercent)
        assertTrue(r.isCompleted)
    }

    @Test fun newCountOnlyForFavorites() {
        assertEquals(3, b(fav = true, new = 3).newEpisodeCount)
        assertEquals(0, b(fav = false, new = 3).newEpisodeCount)
    }

    @Test fun newCountHiddenWhenSettingOff() {
        assertEquals(0, b(show = false, new = 3).newEpisodeCount)
    }

    @Test fun negativeInputsAreClamped() {
        val r = b(total = -4, watched = -1, new = -2, dl = -7)
        assertEquals(0, r.watchedPercent)
        assertEquals(0, r.newEpisodeCount)
        assertEquals(0, r.downloadedEpisodeCount)
    }

    @Test fun flagsAndDownloadedPassThrough() {
        val r = b(fav = true, dl = 4)
        assertTrue(r.isFavorite)
        assertEquals(4, r.downloadedEpisodeCount)
    }
}
