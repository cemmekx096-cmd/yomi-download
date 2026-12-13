// app/src/test/java/id/yomi/app/sources/SourceHealthTest.kt
package id.yomi.app.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SourceHealthTest {
    private var now = 1000L
    private val tracker = SourceHealthTracker { now }

    @Test fun unknownUntilUsed() {
        assertEquals(HealthStatus.UNKNOWN, tracker.get("a").status)
    }

    @Test fun successMakesHealthyAndFailureDegrades() {
        tracker.recordSuccess("a")
        assertEquals(HealthStatus.HEALTHY, tracker.get("a").status)
        tracker.recordFailure("a", "x")
        assertEquals(HealthStatus.DEGRADED, tracker.get("a").status)
        tracker.recordFailure("a", "y")
        assertEquals(HealthStatus.DEGRADED, tracker.get("a").status)
        tracker.recordFailure("a", "z")
        assertEquals(HealthStatus.BROKEN, tracker.get("a").status)
    }

    @Test fun successResetsConsecutiveFailures() {
        repeat(3) { tracker.recordFailure("a", "x") }
        tracker.recordSuccess("a")
        val h = tracker.get("a")
        assertEquals(HealthStatus.HEALTHY, h.status)
        assertEquals(0, h.consecutiveFailures)
        assertEquals(3, h.failures)
        assertEquals(1, h.successes)
    }

    @Test fun recordsMessageAndTimes() {
        now = 5000
        tracker.recordFailure("a", "boom")
        now = 6000
        tracker.recordSuccess("a")
        val h = tracker.get("a")
        assertEquals("boom", h.lastError)
        assertEquals(5000, h.lastErrorAtMillis)
        assertEquals(6000, h.lastOkAtMillis)
    }

    @Test fun sourcesAreIndependentAndResettable() {
        tracker.recordFailure("a", "x")
        assertEquals(HealthStatus.UNKNOWN, tracker.get("b").status)
        tracker.reset("a")
        assertEquals(HealthStatus.UNKNOWN, tracker.get("a").status)
    }

    @Test fun guardReturnsValueAndRecordsSuccess() = runBlocking {
        val r = SourceGuard.run("a", tracker) { 42 }
        assertEquals(42, r.getOrNull())
        assertEquals(1, tracker.get("a").successes)
    }

    @Test fun guardTurnsExceptionsIntoFailure() = runBlocking {
        val r = SourceGuard.run<Int>("a", tracker) { throw IllegalStateException("rusak") }
        assertTrue(r.isFailure)
        assertEquals("rusak", r.exceptionOrNull()!!.message)
        assertEquals(1, tracker.get("a").failures)
    }

    @Test fun guardCatchesMissingLibraryErrors() = runBlocking {
        val r = SourceGuard.run<Int>("a", tracker) { throw NoClassDefFoundError("org/jsoup/Jsoup") }
        assertTrue(r.isFailure)
        assertTrue(r.exceptionOrNull()!!.message!!.startsWith("Pustaka sumber tidak lengkap"))
    }

    @Test fun guardUsesClassNameWhenNoMessage() = runBlocking {
        val r = SourceGuard.run<Int>("a", tracker) { throw IllegalArgumentException() }
        assertEquals("IllegalArgumentException", r.exceptionOrNull()!!.message)
    }

    @Test fun guardRethrowsCancellationWithoutRecording() = runBlocking {
        try {
            SourceGuard.run<Int>("a", tracker) { throw CancellationException("batal") }
            fail("harus dilempar")
        } catch (e: CancellationException) {
            assertEquals(HealthStatus.UNKNOWN, tracker.get("a").status)
        }
    }

    @Test fun guardRethrowsOutOfMemory() = runBlocking {
        try {
            SourceGuard.run<Int>("a", tracker) { throw OutOfMemoryError("habis") }
            fail("harus dilempar")
        } catch (e: OutOfMemoryError) {
            assertNull(tracker.get("a").lastError)
        }
    }

    @Test fun degradedIsNotBroken() {
        repeat(2) { tracker.recordFailure("a", "x") }
        assertFalse(tracker.get("a").status == HealthStatus.BROKEN)
    }
}
