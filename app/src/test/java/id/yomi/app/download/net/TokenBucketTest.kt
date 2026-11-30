// app/src/test/java/id/yomi/app/download/net/TokenBucketTest.kt
package id.yomi.app.download.net

import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenBucketTest {

    private class Clock {
        var nanos = 1_000_000_000L
        fun advanceMs(ms: Long) { nanos += ms * 1_000_000L }
        val fn: () -> Long = { nanos }
    }

    @Test fun `tanpa batas tidak menunggu`() {
        val c = Clock()
        val b = TokenBucket(0, c.fn)
        assertTrue(b.isUnlimited)
        assertEquals(0L, b.reserve(10_000_000))
    }

    @Test fun `burst awal gratis lalu menunggu`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        assertEquals(0L, b.reserve(1000))   // kapasitas penuh 1 detik
        assertEquals(1000L, b.reserve(1000)) // utang 1000 token = 1 detik
    }

    @Test fun `bytes nol atau negatif tidak menunggu`() {
        val b = TokenBucket(1000, Clock().fn)
        assertEquals(0L, b.reserve(0))
        assertEquals(0L, b.reserve(-5))
    }

    @Test fun `token terisi seiring waktu`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        b.reserve(1000)          // kosong
        c.advanceMs(500)         // +500
        assertEquals(0L, b.reserve(500))
    }

    @Test fun `kapasitas dibatasi`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        c.advanceMs(60_000)      // lama menganggur, tetap maksimum 1000
        assertEquals(0L, b.reserve(1000))
        assertEquals(1000L, b.reserve(1000))
    }

    @Test fun `throughput konvergen ke rate`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        var total = 0L
        var elapsedMs = 0L
        repeat(10) {
            val wait = b.reserve(1000)
            c.advanceMs(wait); elapsedMs += wait
            total += 1000
        }
        // 10000 byte, 1000 awal gratis -> 9000 ms
        assertEquals(10_000L, total)
        assertEquals(9000L, elapsedMs)
    }

    @Test fun `setRate mengubah batas`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        b.setRate(2000)
        b.reserve(1000) // token awal 1000 (dipotong ke kapasitas lama), sisa 0
        assertEquals(500L, b.reserve(1000)) // utang 1000 pada 2000 B/s
    }

    @Test fun `setRate nol jadi tanpa batas`() {
        val b = TokenBucket(1000, Clock().fn)
        b.reserve(5000)
        b.setRate(0)
        assertTrue(b.isUnlimited)
        assertEquals(0L, b.reserve(5000))
    }

    @Test fun `jam mundur tidak menambah token`() {
        val c = Clock()
        val b = TokenBucket(1000, c.fn)
        b.reserve(1000)
        c.nanos -= 5_000_000_000L
        assertEquals(1000L, b.reserve(1000))
    }

    @Test fun `aman dipakai banyak thread`() {
        val fixed = AtomicLong(1_000_000_000L)
        val b = TokenBucket(1000, { fixed.get() })
        val threads = (1..8).map { Thread { repeat(100) { b.reserve(10) } } }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        // total diambil 8000; token awal 1000 -> utang 7000; reserve(1) menambah 1 -> sekitar 7001 ms
        val wait = b.reserve(1)
        assertTrue("wait=$wait", wait in 7001L..7002L)
    }
}
