// app/src/test/java/id/yomi/app/download/link/LinkRefreshCacheTest.kt
package id.yomi.app.download.link

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkRefreshCacheTest {

    private var now = 1_000L
    private var calls = 0
    private fun cache(ttl: Long = 15_000L) = LinkRefreshCache<String>(ttl) { now }

    @Test fun `hasil baru dipakai ulang`() = runBlocking {
        val c = cache()
        val a = c.get("e1") { calls++; "link1" }
        now += 5_000
        val b = c.get("e1") { calls++; "link2" }
        assertEquals("link1", a)
        assertEquals("link1", b)
        assertEquals(1, calls)
    }

    @Test fun `setelah lewat ttl bertanya lagi`() = runBlocking {
        val c = cache()
        c.get("e1") { calls++; "link1" }
        now += 15_000
        assertEquals("link2", c.get("e1") { calls++; "link2" })
        assertEquals(2, calls)
    }

    @Test fun `kunci berbeda terpisah`() = runBlocking {
        val c = cache()
        c.get("e1") { calls++; "a" }
        assertEquals("b", c.get("e2") { calls++; "b" })
        assertEquals(2, calls)
    }

    @Test fun `gagal tidak disimpan`() = runBlocking {
        val c = cache()
        assertNull(c.get("e1") { calls++; null })
        assertEquals("ok", c.get("e1") { calls++; "ok" })
        assertEquals(2, calls)
    }

    @Test fun `permintaan bersamaan hanya memanggil sumber sekali`() = runBlocking {
        val c = cache()
        val results = (1..8).map { async { c.get("e1") { calls++; delay(20); "x" } } }.awaitAll()
        assertEquals(List(8) { "x" }, results)
        assertEquals(1, calls)
    }

    @Test fun `forget membuang hasil`() = runBlocking {
        val c = cache()
        c.get("e1") { calls++; "a" }
        c.forget("e1")
        c.get("e1") { calls++; "b" }
        assertEquals(2, calls)
    }
}
