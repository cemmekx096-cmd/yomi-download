// app/src/test/java/id/yomi/app/download/http/LinkHolderTest.kt
package id.yomi.app.download.http

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkHolderTest {

    private val first = LinkInfo("https://a.com/1", mapOf("H" to "1"))

    @Test fun `snapshot awal`() {
        val h = LinkHolder(first)
        assertEquals(first, h.snapshot().info)
        assertEquals(0, h.snapshot().version)
    }

    @Test fun `tanpa pemuat ulang menghasilkan null`() = runBlocking {
        assertNull(LinkHolder(first).refresh(0))
    }

    @Test fun `pemuat ulang mengembalikan link baru dan menaikkan versi`() = runBlocking {
        val h = LinkHolder(first) { LinkInfo("https://a.com/2") }
        assertEquals("https://a.com/2", h.refresh(0)?.url)
        assertEquals(1, h.snapshot().version)
        assertEquals("https://a.com/2", h.snapshot().info.url)
    }

    @Test fun `pemuat ulang gagal tidak mengubah link`() = runBlocking {
        val h = LinkHolder(first) { null }
        assertNull(h.refresh(0))
        assertEquals(0, h.snapshot().version)
        assertEquals(first, h.snapshot().info)
    }

    @Test fun `banyak koneksi serentak hanya memicu satu pembaruan`() = runBlocking {
        val calls = AtomicInteger()
        val h = LinkHolder(first) { delay(50); LinkInfo("https://a.com/new${calls.incrementAndGet()}") }
        val results = (1..10).map { async(Dispatchers.Default) { h.refresh(0) } }.awaitAll()
        assertEquals(1, calls.get())
        assertEquals(setOf("https://a.com/new1"), results.map { it!!.url }.toSet())
    }

    @Test fun `versi lebih baru memicu pembaruan lagi`() = runBlocking {
        val calls = AtomicInteger()
        val h = LinkHolder(first) { LinkInfo("https://a.com/n${calls.incrementAndGet()}") }
        h.refresh(0)
        assertEquals("https://a.com/n2", h.refresh(1)?.url)
        assertEquals(2, calls.get())
    }
}
