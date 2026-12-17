// app/src/test/java/id/yomi/app/library/DetailProgressTest.kt
package id.yomi.app.library

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailProgressTest {
    private fun ep(
        url: String,
        number: Float,
        watched: Boolean = false,
        pos: Long = 0,
        dur: Long? = null,
        last: Long = 0,
        key: String = "k",
    ) = LibraryEpisodeEntity(
        episodeId = "$key/$url", seriesId = "k:a", number = number, watched = watched,
        positionMs = pos, durationMs = dur, lastWatchedAtMillis = last, firstSeenAtMillis = 1,
    )

    @Test fun byUrlSkipsUntouchedEpisodes() {
        val m = DetailProgress.byUrl(listOf(ep("/e1", 1f), ep("/e2", 2f, watched = true, last = 5)), "k")
        assertEquals(setOf("/e2"), m.keys)
        assertTrue(m.getValue("/e2").watched)
    }

    @Test fun byUrlCarriesPositionAndDuration() {
        val p = DetailProgress.byUrl(listOf(ep("/e1", 1f, pos = 60_000, dur = 1_400_000, last = 9)), "k").getValue("/e1")
        assertEquals(60_000L, p.positionMs)
        assertEquals(1_400_000L, p.durationMs)
        assertEquals(9L, p.updatedAtMs)
    }

    @Test fun byUrlUnknownDurationBecomesZero() {
        assertEquals(0L, DetailProgress.byUrl(listOf(ep("/e1", 1f, pos = 9000, last = 1)), "k").getValue("/e1").durationMs)
    }

    @Test fun byUrlTreatsPositionOnlyRowAsTouched() {
        assertEquals(setOf("/e1"), DetailProgress.byUrl(listOf(ep("/e1", 1f, pos = 9000)), "k").keys)
    }

    @Test fun byUrlTreatsLastWatchedOnlyRowAsTouched() {
        assertEquals(setOf("/e1"), DetailProgress.byUrl(listOf(ep("/e1", 1f, last = 3)), "k").keys)
    }

    @Test fun byUrlIgnoresOtherSources() {
        assertTrue(DetailProgress.byUrl(listOf(ep("/e1", 1f, watched = true, key = "lain")), "k").isEmpty())
    }

    @Test fun urlOfKeepsSlashesInsideUrl() {
        assertEquals("/a/b/c", DetailProgress.urlOf("k//a/b/c", "k"))
        assertNull(DetailProgress.urlOf("k//a", "x"))
        assertNull(DetailProgress.urlOf("tanpa-garis-miring", "k"))
    }

    @Test fun resumeIsNullWithoutEpisodes() {
        assertNull(DetailProgress.resume(emptyList(), "k"))
    }

    @Test fun resumeStartsAtFirstEpisodeWhenNothingWatched() {
        val r = DetailProgress.resume(listOf(ep("/e2", 2f), ep("/e1", 1f)), "k")!!
        assertEquals("k//e1", r.episodeId)
        assertEquals("/e1", r.episodeUrl)
        assertEquals("Mulai Episode 1", r.text)
    }

    @Test fun resumeContinuesInProgressEpisodeWithTime() {
        val rows = listOf(ep("/e1", 1f, watched = true, last = 1), ep("/e2", 2f, pos = 723_000, dur = 1_400_000, last = 2), ep("/e3", 3f))
        val r = DetailProgress.resume(rows, "k")!!
        assertEquals("/e2", r.episodeUrl)
        assertEquals("Lanjut Episode 2 · 12:03", r.text)
    }

    @Test fun resumeGoesToNextEpisodeAfterWatchedOnes() {
        val rows = listOf(ep("/e1", 1f, watched = true, last = 1), ep("/e2", 2f), ep("/e3", 3f))
        val r = DetailProgress.resume(rows, "k")!!
        assertEquals("/e2", r.episodeUrl)
        assertEquals("Lanjut Episode 2", r.text)
    }

    @Test fun resumeRewatchWhenAllWatched() {
        val rows = listOf(ep("/e2", 2f, watched = true, last = 2), ep("/e1", 1f, watched = true, last = 1))
        val r = DetailProgress.resume(rows, "k")!!
        assertEquals("/e1", r.episodeUrl)
        assertEquals("Tonton ulang Episode 1", r.text)
    }

    @Test fun resumeIgnoresRowsFromOtherSources() {
        val rows = listOf(ep("/x1", 1f, watched = true, last = 1, key = "lain"), ep("/e1", 1f))
        val r = DetailProgress.resume(rows, "k")!!
        assertEquals("/e1", r.episodeUrl)
        assertEquals("Mulai Episode 1", r.text)
    }

    @Test fun resumeIsNullWhenOnlyOtherSourceRows() {
        assertNull(DetailProgress.resume(listOf(ep("/x1", 1f, key = "lain")), "k"))
    }

    @Test fun formatNumberDropsTrailingZero() {
        assertEquals("5", DetailProgress.formatNumber(5f))
        assertEquals("3.5", DetailProgress.formatNumber(3.5f))
        assertEquals("120", DetailProgress.formatNumber(120f))
    }
}
