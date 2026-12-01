// app/src/test/java/id/yomi/app/download/net/ProbeParserTest.kt
package id.yomi.app.download.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeParserTest {

    @Test fun `200 dengan range dan ukuran`() {
        val p = ProbeParser.parse(200, mapOf(
            "Content-Length" to "1000", "Accept-Ranges" to "bytes", "ETag" to "\"abc\"",
            "Last-Modified" to "Wed, 21 Oct 2015 07:28:00 GMT", "Content-Type" to "Video/MP4; charset=x",
        ))
        assertEquals(1000L, p.contentLength)
        assertTrue(p.acceptsRanges)
        assertTrue(p.canUseMultiConnection)
        assertEquals("video/mp4", p.contentType)
        assertEquals("\"abc\"", p.etag)
    }

    @Test fun `nama header tidak peka huruf`() {
        val p = ProbeParser.parse(200, mapOf("content-length" to "5", "ACCEPT-RANGES" to "Bytes"))
        assertEquals(5L, p.contentLength)
        assertTrue(p.acceptsRanges)
    }

    @Test fun `accept ranges none`() {
        val p = ProbeParser.parse(200, mapOf("Content-Length" to "1000", "Accept-Ranges" to "none"))
        assertFalse(p.acceptsRanges)
        assertFalse(p.canUseMultiConnection)
    }

    @Test fun `206 membaca total dari content range`() {
        val p = ProbeParser.parse(206, mapOf("Content-Range" to "bytes 0-0/12345", "Content-Length" to "1"))
        assertEquals(12345L, p.contentLength)
        assertTrue(p.acceptsRanges)
        assertTrue(p.canUseMultiConnection)
    }

    @Test fun `206 dengan total tidak diketahui`() {
        val p = ProbeParser.parse(206, mapOf("Content-Range" to "bytes 0-0/*"))
        assertNull(p.contentLength)
        assertFalse(p.canUseMultiConnection)
    }

    @Test fun `tanpa ukuran`() {
        val p = ProbeParser.parse(200, mapOf("Accept-Ranges" to "bytes"))
        assertNull(p.contentLength)
        assertFalse(p.canUseMultiConnection)
    }

    @Test fun `content length tidak valid`() {
        assertNull(ProbeParser.parse(200, mapOf("Content-Length" to "abc")).contentLength)
        assertNull(ProbeParser.parse(200, mapOf("Content-Length" to "-1")).contentLength)
    }

    @Test fun `ifRange memilih etag kuat`() {
        val p = ProbeParser.parse(200, mapOf("ETag" to "\"v1\"", "Last-Modified" to "LM"))
        assertEquals("\"v1\"", p.ifRangeValue())
    }

    @Test fun `ifRange menghindari etag lemah`() {
        val p = ProbeParser.parse(200, mapOf("ETag" to "W/\"v1\"", "Last-Modified" to "LM"))
        assertEquals("LM", p.ifRangeValue())
        assertEquals("W/\"v1\"", p.validator())
    }

    @Test fun `tanpa validator`() {
        val p = ProbeParser.parse(200, emptyMap())
        assertNull(p.ifRangeValue())
        assertNull(p.validator())
    }

    @Test fun `header kosong dianggap tidak ada`() {
        val p = ProbeParser.parse(200, mapOf("ETag" to "  ", "Content-Type" to ""))
        assertNull(p.etag)
        assertNull(p.contentType)
    }

    @Test fun `range dihormati hanya pada 206`() {
        assertTrue(ProbeParser.honoredRange(206))
        assertFalse(ProbeParser.honoredRange(200))
    }
}
