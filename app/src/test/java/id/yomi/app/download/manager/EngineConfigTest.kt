// app/src/test/java/id/yomi/app/download/manager/EngineConfigTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.RateLimiter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineConfigTest {

    @Test fun `nilai bawaan`() {
        val c = EngineConfig()
        assertEquals(2, c.settings.maxConcurrentTasks)
        assertEquals(4, c.settings.connectionsPerFile)
        assertTrue(c.limiter.isUnlimited)
        assertEquals(8, c.hostLimiter.limitFor("a.com"))
    }

    @Test fun `nilai di luar rentang dipangkas`() {
        val c = EngineConfig()
        c.apply(EngineSettings(maxConcurrentTasks = 0, connectionsPerFile = 99, speedLimitKbps = -5, connectionsPerHost = 1000))
        assertEquals(1, c.settings.maxConcurrentTasks)
        assertEquals(16, c.settings.connectionsPerFile)
        assertNull(c.settings.speedLimitKbps)
        assertEquals(32, c.hostLimiter.limitFor("a.com"))
        c.apply(EngineSettings(maxConcurrentTasks = 50, connectionsPerFile = -1, connectionsPerHost = 0))
        assertEquals(8, c.settings.maxConcurrentTasks)
        assertEquals(1, c.settings.connectionsPerFile)
        assertEquals(1, c.hostLimiter.limitFor("a.com"))
    }

    @Test fun `batas kecepatan dikonversi dan diterapkan`() = runBlocking {
        val waits = mutableListOf<Long>()
        val limiter = RateLimiter(0L, { 1_000_000_000L }) { waits += it }
        val c = EngineConfig(limiter, HostLimiter(8))
        c.apply(EngineSettings(speedLimitKbps = 8)) // 8 kbps = 1000 byte/detik
        assertFalse(limiter.isUnlimited)
        // Pembatas yang baru dinyalakan mulai dari ember kosong: 1000 byte = 1 detik, utang menumpuk.
        limiter.acquire(1000)
        limiter.acquire(500)
        assertEquals(listOf(1000L, 1500L), waits)
        c.apply(EngineSettings(speedLimitKbps = null))
        assertTrue(limiter.isUnlimited)
    }

    @Test fun `pengaturan awal ikut diterapkan ke limiter bersama`() {
        val limiter = RateLimiter(0L)
        val hosts = HostLimiter(8)
        EngineConfig(limiter, hosts, EngineSettings(speedLimitKbps = 1000, connectionsPerHost = 3))
        assertFalse(limiter.isUnlimited)
        assertEquals(3, hosts.limitFor("a.com"))
    }

    @Test fun `pemulihan batas host`() {
        val c = EngineConfig()
        c.hostLimiter.setLimit("a.com", 1)
        assertEquals(1, c.hostLimiter.limitFor("a.com"))
        c.restoreHostLimits()
        assertEquals(8, c.hostLimiter.limitFor("a.com"))
    }
}
