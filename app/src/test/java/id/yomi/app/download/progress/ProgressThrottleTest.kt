// app/src/test/java/id/yomi/app/download/progress/ProgressThrottleTest.kt
package id.yomi.app.download.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressThrottleTest {

    private var now = 10_000L
    private fun throttle(ms: Long = 1000L) = ProgressThrottle(ms) { now }

    @Test fun `panggilan pertama selalu lolos`() {
        assertTrue(throttle().shouldEmit(0))
    }

    @Test fun `terlalu cepat ditahan`() {
        val t = throttle()
        assertTrue(t.shouldEmit(100))
        now += 500
        assertFalse(t.shouldEmit(200))
    }

    @Test fun `lolos setelah interval bila byte berubah`() {
        val t = throttle()
        t.shouldEmit(100)
        now += 1000
        assertTrue(t.shouldEmit(200))
    }

    @Test fun `byte sama tidak dilaporkan ulang`() {
        val t = throttle()
        t.shouldEmit(100)
        now += 5000
        assertFalse(t.shouldEmit(100))
    }

    @Test fun `force selalu lolos`() {
        val t = throttle()
        t.shouldEmit(100)
        assertTrue(t.shouldEmit(100, force = true))
    }

    @Test fun `interval dihitung dari laporan terakhir`() {
        val t = throttle()
        t.shouldEmit(1)
        now += 1000; assertTrue(t.shouldEmit(2))
        now += 999; assertFalse(t.shouldEmit(3))
        now += 1; assertTrue(t.shouldEmit(3))
    }

    @Test fun `reset memulai ulang`() {
        val t = throttle()
        t.shouldEmit(100)
        t.reset()
        assertTrue(t.shouldEmit(100))
    }

    @Test fun `interval nol melaporkan tiap perubahan`() {
        val t = throttle(0)
        assertTrue(t.shouldEmit(1))
        assertTrue(t.shouldEmit(2))
        assertFalse(t.shouldEmit(2))
        assertEquals(true, t.shouldEmit(3))
    }
}
