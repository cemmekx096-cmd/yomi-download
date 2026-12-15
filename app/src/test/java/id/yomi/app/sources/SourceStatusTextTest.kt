// app/src/test/java/id/yomi/app/sources/SourceStatusTextTest.kt
package id.yomi.app.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceStatusTextTest {
    private val now = 10_000_000_000L

    @Test fun unknownHasNoDetail() {
        val v = SourceStatusText.view(SourceHealth(), now)
        assertEquals("Belum dipakai", v.label)
        assertNull(v.detail)
        assertEquals(StatusLevel.NEUTRAL, v.level)
    }

    @Test fun healthyShowsLastSuccess() {
        val v = SourceStatusText.view(SourceHealth(successes = 3, lastOkAtMillis = now - 5 * 60_000), now)
        assertEquals("Sehat", v.label)
        assertEquals("Terakhir berhasil 5 menit lalu", v.detail)
        assertEquals(StatusLevel.GOOD, v.level)
    }

    @Test fun degradedShowsErrorAndLevelWarn() {
        val h = SourceHealth(failures = 1, consecutiveFailures = 1, lastError = "HTTP 503", lastErrorAtMillis = now - 2 * 3_600_000)
        val v = SourceStatusText.view(h, now)
        assertEquals("Terganggu", v.label)
        assertEquals("Galat terakhir 2 jam lalu: HTTP 503", v.detail)
        assertEquals(StatusLevel.WARN, v.level)
    }

    @Test fun brokenMentionsConsecutiveFailures() {
        val h = SourceHealth(failures = 4, consecutiveFailures = 4, lastError = "x", lastErrorAtMillis = now)
        val v = SourceStatusText.view(h, now)
        assertEquals("Rusak", v.label)
        assertEquals("Galat terakhir baru saja (4 kali beruntun): x", v.detail)
        assertEquals(StatusLevel.BAD, v.level)
    }

    @Test fun twoFailuresInARowAreMentioned() {
        val h = SourceHealth(failures = 2, consecutiveFailures = 2, lastError = "x", lastErrorAtMillis = now)
        assertEquals("Galat terakhir baru saja (2 kali beruntun): x", SourceStatusText.view(h, now).detail)
    }

    @Test fun singleFailureDoesNotMentionStreak() {
        val h = SourceHealth(failures = 1, consecutiveFailures = 1, lastError = "x", lastErrorAtMillis = now)
        assertTrue(!SourceStatusText.view(h, now).detail!!.contains("beruntun"))
    }

    @Test fun longErrorIsTruncatedAndNewlinesFlattened() {
        val long = "a".repeat(200) + "\nb"
        val h = SourceHealth(failures = 3, consecutiveFailures = 3, lastError = long, lastErrorAtMillis = now)
        val detail = SourceStatusText.view(h, now).detail!!
        assertTrue(detail.endsWith("…"))
        assertTrue(!detail.contains('\n'))
        assertEquals(120, detail.substringAfter(": ").removeSuffix("…").length)
    }

    @Test fun exactlyMaxLengthErrorIsNotTruncated() {
        val h = SourceHealth(failures = 1, consecutiveFailures = 1, lastError = "c".repeat(120), lastErrorAtMillis = now)
        assertTrue(!SourceStatusText.view(h, now).detail!!.endsWith("…"))
    }

    @Test fun blankErrorShowsOnlyHeader() {
        val h = SourceHealth(failures = 1, consecutiveFailures = 1, lastError = "  ", lastErrorAtMillis = now)
        assertEquals("Galat terakhir baru saja", SourceStatusText.view(h, now).detail)
    }

    @Test fun agoBuckets() {
        assertEquals("baru saja", SourceStatusText.ago(now, now))
        assertEquals("baru saja", SourceStatusText.ago(now - 59_000, now))
        assertEquals("1 menit lalu", SourceStatusText.ago(now - 60_000, now))
        assertEquals("59 menit lalu", SourceStatusText.ago(now - 59 * 60_000, now))
        assertEquals("1 jam lalu", SourceStatusText.ago(now - 3_600_000, now))
        assertEquals("23 jam lalu", SourceStatusText.ago(now - 23 * 3_600_000, now))
        assertEquals("1 hari lalu", SourceStatusText.ago(now - 86_400_000, now))
        assertEquals("3 hari lalu", SourceStatusText.ago(now - 3 * 86_400_000, now))
    }

    @Test fun futureTimestampIsJustNow() {
        assertEquals("baru saja", SourceStatusText.ago(now + 5000, now))
    }
}
