// app/src/test/java/id/yomi/app/download/net/HostLimiterTest.kt
package id.yomi.app.download.net

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HostLimiterTest {

    @Test fun `host dari url`() {
        assertEquals("cdn.example.com", HostLimiter.hostOf("https://CDN.Example.com/a/b.mp4?x=1"))
        assertEquals("cdn.example.com", HostLimiter.hostOf("https://cdn.example.com:8443/a"))
        assertEquals("cdn.example.com", HostLimiter.hostOf("https://user:pw@cdn.example.com/a"))
        assertEquals("cdn.example.com", HostLimiter.hostOf("https://cdn.example.com?x=1"))
        assertEquals("[::1]", HostLimiter.hostOf("http://[::1]:8080/x"))
        assertEquals("", HostLimiter.hostOf("bukan url"))
    }

    @Test fun `batas tidak terlampaui`() = runBlocking {
        val limiter = HostLimiter(3)
        val running = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val jobs = (1..20).map {
            async(Dispatchers.Default) {
                limiter.withPermit("https://a.com/x") {
                    val now = running.incrementAndGet()
                    peak.updateAndGet { p -> maxOf(p, now) }
                    delay(5)
                    running.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()
        assertTrue("peak=${peak.get()}", peak.get() <= 3)
        assertEquals(0, limiter.activeFor("a.com"))
    }

    @Test fun `host berbeda tidak saling menunggu`() = runBlocking {
        val limiter = HostLimiter(1)
        val gate = CompletableDeferred<Unit>()
        val first = launch { limiter.withPermit("https://a.com/x") { gate.await() } }
        delay(50)
        // host lain tetap bisa lewat walau a.com penuh
        withTimeout(2000) { limiter.withPermit("https://b.com/x") { } }
        gate.complete(Unit)
        first.join()
    }

    @Test fun `jatah dikembalikan saat block melempar`() = runBlocking {
        val limiter = HostLimiter(1)
        try {
            limiter.withPermit("https://a.com/x") { throw IllegalStateException("x") }
        } catch (_: IllegalStateException) { }
        assertEquals(0, limiter.activeFor("a.com"))
        withTimeout(2000) { limiter.withPermit("https://a.com/x") { } }
    }

    @Test fun `pembatalan penunggu tidak membocorkan jatah`() = runBlocking {
        val limiter = HostLimiter(1)
        val gate = CompletableDeferred<Unit>()
        val holder = launch { limiter.withPermit("https://a.com/x") { gate.await() } }
        delay(50)
        val waiter = launch { limiter.withPermit("https://a.com/x") { } }
        delay(50)
        waiter.cancelAndJoin()
        gate.complete(Unit)
        holder.join()
        assertEquals(0, limiter.activeFor("a.com"))
        withTimeout(2000) { limiter.withPermit("https://a.com/x") { } }
    }

    @Test fun `menaikkan batas membangunkan penunggu`() = runBlocking {
        val limiter = HostLimiter(1)
        val gate = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val holder = launch { limiter.withPermit("https://a.com/x") { gate.await() } }
        delay(50)
        val waiter = launch { limiter.withPermit("https://a.com/x") { done.complete(Unit) } }
        delay(50)
        assertTrue(!done.isCompleted)
        limiter.setLimit("a.com", 2)
        withTimeout(2000) { done.await() }
        gate.complete(Unit)
        holder.join(); waiter.join()
    }

    @Test fun `batas bawaan dan khusus`() {
        val limiter = HostLimiter(4)
        assertEquals(4, limiter.limitFor("a.com"))
        limiter.setLimit("A.com", 2)
        assertEquals(2, limiter.limitFor("a.com"))
        limiter.setDefaultLimit(6)
        assertEquals(2, limiter.limitFor("a.com"))
        assertEquals(6, limiter.limitFor("b.com"))
        limiter.clearLimit("a.com")
        assertEquals(6, limiter.limitFor("a.com"))
    }

    @Test fun `semua batas khusus dihapus`() {
        val limiter = HostLimiter(4)
        limiter.setLimit("a.com", 1)
        limiter.setLimit("b.com", 2)
        limiter.clearAllLimits()
        assertEquals(4, limiter.limitFor("a.com"))
        assertEquals(4, limiter.limitFor("b.com"))
    }

    @Test fun `batas minimal satu`() {
        val limiter = HostLimiter(0)
        assertEquals(1, limiter.limitFor("a.com"))
        limiter.setDefaultLimit(-3)
        assertEquals(1, limiter.limitFor("a.com"))
    }
}
