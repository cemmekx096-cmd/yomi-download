// app/src/test/java/id/yomi/app/library/WatchRecorderTest.kt
package id.yomi.app.library

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.player.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchRecorderTest {
    private fun ep(
        watched: Boolean = false,
        pos: Long = 0,
        dur: Long? = null,
        last: Long = 0,
        isNew: Boolean = false,
    ) = LibraryEpisodeEntity(
        episodeId = "k/e1", seriesId = "k:a", number = 1f, watched = watched, positionMs = pos,
        durationMs = dur, lastWatchedAtMillis = last, firstSeenAtMillis = 1, isNew = isNew,
    )

    @Test fun incognitoChangesNothing() {
        val e = ep()
        assertSame(e, WatchRecorder.record(e, WatchProgress(5000, 100000, 9, false), incognito = true))
    }

    @Test fun partialProgressStoresPositionAndDurationAndClearsNew() {
        val r = WatchRecorder.record(ep(isNew = true), WatchProgress(60_000, 1_400_000, 123, false), false)
        assertEquals(60_000L, r.positionMs)
        assertEquals(1_400_000L, r.durationMs)
        assertEquals(123L, r.lastWatchedAtMillis)
        assertFalse(r.watched)
        assertFalse(r.isNew)
    }

    @Test fun finishedMarksWatchedAndResetsPosition() {
        val r = WatchRecorder.record(ep(pos = 900_000), WatchProgress(50_000, 1_400_000, 5, true), false)
        assertTrue(r.watched)
        assertEquals(0L, r.positionMs)
    }

    @Test fun watchedIsStickyWhenRewatchingPartially() {
        val r = WatchRecorder.record(ep(watched = true), WatchProgress(30_000, 1_400_000, 7, false), false)
        assertTrue(r.watched)
        assertEquals(30_000L, r.positionMs)
    }

    @Test fun unknownDurationKeepsOldDuration() {
        val r = WatchRecorder.record(ep(dur = 1_000_000), WatchProgress(10_000, 0, 7, false), false)
        assertEquals(1_000_000L, r.durationMs)
    }

    @Test fun removedRecordResetsPositionButKeepsWatchedAndLastTime() {
        val r = WatchRecorder.record(ep(watched = true, pos = 40_000, last = 77), null, false)
        assertEquals(0L, r.positionMs)
        assertTrue(r.watched)
        assertEquals(77L, r.lastWatchedAtMillis)
    }

    @Test fun removedRecordWithNoPositionIsSameInstance() {
        val e = ep()
        assertSame(e, WatchRecorder.record(e, null, false))
    }

    @Test fun incognitoAlsoIgnoresRemoval() {
        val e = ep(pos = 5000)
        assertSame(e, WatchRecorder.record(e, null, true))
    }
}
