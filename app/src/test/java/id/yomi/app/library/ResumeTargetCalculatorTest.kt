// app/src/test/java/id/yomi/app/library/ResumeTargetCalculatorTest.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.ResumeLabel
import id.yomi.app.contract.ResumeTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeTargetCalculatorTest {
    private fun ep(n: Int, watched: Boolean = false, pos: Long = 0, last: Long = 0) =
        EpisodeProgress(EpisodeId("e$n"), n.toFloat(), watched, pos, last)

    private fun calc(vararg e: EpisodeProgress) = ResumeTargetCalculator.calculate(e.toList())

    @Test fun noEpisodes() {
        assertEquals(ResumeTarget(null, ResumeLabel.START, 0), calc())
    }

    @Test fun nothingWatchedStartsAtLowestNumber() {
        // urutan masukan acak; terkecil menang
        assertEquals(ResumeTarget(EpisodeId("e1"), ResumeLabel.START, 0), calc(ep(3), ep(1), ep(2)))
    }

    @Test fun allWatchedRewatchesFromFirst() {
        assertEquals(
            ResumeTarget(EpisodeId("e1"), ResumeLabel.REWATCH, 0),
            calc(ep(2, true), ep(1, true), ep(3, true, pos = 999)),
        )
    }

    @Test fun inProgressEpisodeContinuesAtItsPosition() {
        assertEquals(
            ResumeTarget(EpisodeId("e3"), ResumeLabel.CONTINUE, 5000),
            calc(ep(1, true), ep(2, true), ep(3, pos = 5000, last = 10), ep(4)),
        )
    }

    @Test fun mostRecentlyWatchedInProgressWins() {
        assertEquals(
            ResumeTarget(EpisodeId("e5"), ResumeLabel.CONTINUE, 700),
            calc(ep(2, pos = 9000, last = 100), ep(5, pos = 700, last = 200)),
        )
    }

    @Test fun inProgressWithoutAnyWatchedStillContinues() {
        assertEquals(
            ResumeTarget(EpisodeId("e1"), ResumeLabel.CONTINUE, 1200),
            calc(ep(1, pos = 1200, last = 5), ep(2)),
        )
    }

    @Test fun nextAfterHighestWatched() {
        assertEquals(
            ResumeTarget(EpisodeId("e4"), ResumeLabel.CONTINUE, 0),
            calc(ep(1, true), ep(2), ep(3, true), ep(4), ep(5)),
        )
    }

    @Test fun nothingAheadFallsBackToFirstUnwatched() {
        assertEquals(
            ResumeTarget(EpisodeId("e1"), ResumeLabel.CONTINUE, 0),
            calc(ep(1), ep(2, true), ep(3, true)),
        )
    }

    @Test fun decimalNumbersAreOrderedNumerically() {
        val e = listOf(
            EpisodeProgress(EpisodeId("a"), 5.5f, false, 0, 0),
            EpisodeProgress(EpisodeId("b"), 5f, true, 0, 0),
            EpisodeProgress(EpisodeId("c"), 6f, false, 0, 0),
        )
        assertEquals(EpisodeId("a"), ResumeTargetCalculator.calculate(e).episodeId)
    }
}
