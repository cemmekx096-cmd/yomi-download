// app/src/test/java/id/yomi/app/library/EpisodeDiffTest.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeDiffTest {
    private fun ids(vararg s: String) = s.map { EpisodeId(it) }

    @Test fun firstSyncIsNotNewForUser() {
        val d = EpisodeDiff.compute(emptyList(), ids("1", "2", "3"))
        assertTrue(d.isFirstSync)
        assertEquals(ids("1", "2", "3"), d.added)
        assertTrue(d.newForUser.isEmpty())
    }

    @Test fun newEpisodesAreReportedInSourceOrder() {
        val d = EpisodeDiff.compute(ids("1", "2"), ids("4", "2", "1", "3"))
        assertFalse(d.isFirstSync)
        assertEquals(ids("4", "3"), d.newForUser)
        assertTrue(d.removed.isEmpty())
    }

    @Test fun removedEpisodesAreReported() {
        val d = EpisodeDiff.compute(ids("1", "2", "3"), ids("1", "3"))
        assertEquals(ids("2"), d.removed)
        assertTrue(d.added.isEmpty())
    }

    @Test fun noChange() {
        val d = EpisodeDiff.compute(ids("1", "2"), ids("2", "1"))
        assertTrue(d.added.isEmpty() && d.removed.isEmpty() && d.newForUser.isEmpty())
    }

    @Test fun duplicatesInSourceCountOnce() {
        val d = EpisodeDiff.compute(ids("1"), ids("1", "2", "2"))
        assertEquals(ids("2"), d.added)
    }

    @Test fun sourceReturningNothingMarksAllRemovedButNotFirstSync() {
        val d = EpisodeDiff.compute(ids("1", "2"), emptyList())
        assertEquals(ids("1", "2"), d.removed)
        assertFalse(d.isFirstSync)
    }
}
