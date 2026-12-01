// app/src/test/java/id/yomi/app/download/http/HttpProberTest.kt
package id.yomi.app.download.http

import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.testutil.FakeHttpTransport
import id.yomi.app.download.testutil.testBytes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class HttpProberTest {

    @Test fun `server dengan range`() = runBlocking {
        val t = FakeHttpTransport(testBytes(5000))
        val r = HttpProber(t).probe("https://a.com/v.mp4", mapOf("Referer" to "https://a.com"))
        assertEquals(5000L, r.contentLength)
        assertTrue(r.canUseMultiConnection)
        assertEquals("\"v1\"", r.etag)
        val req = t.requests.single()
        assertEquals(0L, req.rangeStart)
        assertEquals(0L, req.rangeEndInclusive)
        assertEquals("bytes=0-0", req.effectiveHeaders()["Range"])
        assertEquals("https://a.com", req.effectiveHeaders()["Referer"])
        assertTrue(t.responses.single().closed)
    }

    @Test fun `server tanpa range`() = runBlocking {
        val t = FakeHttpTransport(testBytes(5000), supportsRange = false)
        val r = HttpProber(t).probe("https://a.com/v.mp4", emptyMap())
        assertEquals(5000L, r.contentLength)
        assertFalse(r.acceptsRanges)
        assertFalse(r.canUseMultiConnection)
    }

    @Test fun `tanpa etag`() = runBlocking {
        val t = FakeHttpTransport(testBytes(10), etag = null)
        assertNull(HttpProber(t).probe("https://a.com/v", emptyMap()).validator())
    }

    @Test fun `404 dilempar sebagai gagal terklasifikasi`() = runBlocking {
        val t = FakeHttpTransport(testBytes(10))
        t.script(404)
        try {
            HttpProber(t).probe("https://a.com/v", emptyMap())
            fail("seharusnya gagal")
        } catch (e: DownloadFailure) {
            assertEquals(ErrorKind.NOT_FOUND, e.error.kind)
        }
        assertTrue(t.responses.single().closed)
    }

    @Test fun `429 membawa retry after`() = runBlocking {
        val t = FakeHttpTransport(testBytes(10))
        t.script(429, mapOf("retry-after" to "30"))
        try {
            HttpProber(t).probe("https://a.com/v", emptyMap())
            fail("seharusnya gagal")
        } catch (e: DownloadFailure) {
            assertEquals(ErrorKind.RATE_LIMITED, e.error.kind)
            assertEquals(30_000L, e.error.retryAfterMs)
        }
    }
}
