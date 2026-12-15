// app/src/test/java/id/yomi/app/library/EpisodeNumbersTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeNumbersTest {
    @Test fun sourceNumberWinsWhenPositive() {
        assertEquals(7f, EpisodeNumbers.resolve(7f, "Episode 99", 0), 0.0f)
    }

    @Test fun unknownSourceNumberReadsLabeledNameNumber() {
        assertEquals(12f, EpisodeNumbers.resolve(-1f, "Episode 12", 0), 0.0f)
        assertEquals(3.5f, EpisodeNumbers.resolve(0f, "Ep. 3.5", 0), 0.0f)
        assertEquals(5f, EpisodeNumbers.resolve(-1f, "Naruto Season 2 Episode 5 [1080p]", 0), 0.0f)
        assertEquals(8f, EpisodeNumbers.resolve(-1f, "E8", 0), 0.0f)
        assertEquals(4f, EpisodeNumbers.resolve(-1f, "EPS 4 Sub Indo", 0), 0.0f)
    }

    @Test fun unlabeledNameFallsBackToLastNumber() {
        assertEquals(24f, EpisodeNumbers.resolve(-1f, "Sword Art 2 - 24", 0), 0.0f)
    }

    @Test fun noNumberAnywhereUsesIndexPlusOne() {
        assertEquals(1f, EpisodeNumbers.resolve(-1f, "Special", 0), 0.0f)
        assertEquals(4f, EpisodeNumbers.resolve(-1f, "", 3), 0.0f)
    }

    @Test fun zeroInNameIsNotAValidNumber() {
        assertEquals(3f, EpisodeNumbers.resolve(-1f, "Episode 0", 2), 0.0f)
    }

    @Test fun letterEInsideWordsIsNotALabel() {
        assertNull(EpisodeNumbers.fromName("Re:Zero"))
        assertEquals(2f, EpisodeNumbers.fromName("Re:Zero 2")!!, 0.0f)
    }
}
