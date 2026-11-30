// app/src/test/java/id/yomi/app/download/net/RateLimiterTest.kt
package id.yomi.app.download.net

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RateLimiterTest {

    private val waits = mutableListOf<Long>()
    private val clock = { 1_000_000_000L }

    private fun limiter(rate: Long) = RateLimiter(rate, clock) { waits += it }

    @Test fun `tanpa batas tidak tidur`() = runBlocking {
        val l = limiter(0)
        l.acquire(1_000_000)
        assertTrue(l.isUnlimited)
        assertTrue(waits.isEmpty())
    }

    @Test fun `melebihi burst tidur`() = runBlocking {
        val l = limiter(1000)
        l.acquire(1000)
        assertTrue(waits.isEmpty())
        l.acquire(500)
        assertEquals(listOf(500L), waits)
    }

    @Test fun `batas bisa diubah`() = runBlocking {
        val l = limiter(1000)
        l.setBytesPerSec(0)
        l.acquire(5_000_000)
        assertTrue(waits.isEmpty())
    }

    @Test fun `konversi kbps ke byte per detik`() {
        assertEquals(0L, SpeedLimits.kbpsToBytesPerSec(null))
        assertEquals(0L, SpeedLimits.kbpsToBytesPerSec(0))
        assertEquals(0L, SpeedLimits.kbpsToBytesPerSec(-1))
        assertEquals(125_000L, SpeedLimits.kbpsToBytesPerSec(1000))
        assertEquals(1_250_000L, SpeedLimits.kbpsToBytesPerSec(10_000))
    }

    @Test fun `konversi mbps ke kbps`() {
        assertEquals(0, SpeedLimits.mbpsToKbps(0.0))
        assertEquals(0, SpeedLimits.mbpsToKbps(-2.0))
        assertEquals(1500, SpeedLimits.mbpsToKbps(1.5))
        assertEquals(10_000, SpeedLimits.mbpsToKbps(10.0))
    }
}
