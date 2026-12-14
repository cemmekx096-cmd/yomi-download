// app/src/test/java/id/yomi/app/sources/hls/HlsUrlTest.kt
package id.yomi.app.sources.hls

import org.junit.Assert.assertEquals
import org.junit.Test

class HlsUrlTest {
    private val base = "https://cdn.example.com/a/b/master.m3u8?x=1"

    @Test fun absoluteStaysAbsolute() {
        assertEquals("http://z.com/v.m3u8", HlsUrl.resolve(base, "http://z.com/v.m3u8"))
    }

    @Test fun relativeResolvesAgainstBaseFolder() {
        assertEquals("https://cdn.example.com/a/b/720/i.m3u8", HlsUrl.resolve(base, "720/i.m3u8"))
        assertEquals("https://cdn.example.com/a/c.m3u8", HlsUrl.resolve(base, "../c.m3u8"))
    }

    @Test fun rootRelativeUsesHostOnly() {
        assertEquals("https://cdn.example.com/q/r.m3u8", HlsUrl.resolve(base, "/q/r.m3u8"))
    }

    @Test fun protocolRelativeTakesBaseScheme() {
        assertEquals("https://o.example.com/v.m3u8", HlsUrl.resolve(base, "//o.example.com/v.m3u8"))
        assertEquals("http://o.example.com/v.m3u8", HlsUrl.resolve("http://h.com/m.m3u8", "//o.example.com/v.m3u8"))
    }

    @Test fun emptyRefReturnsBase() {
        assertEquals(base, HlsUrl.resolve(base, "  "))
    }

    @Test fun spacesInPathDoNotCrash() {
        assertEquals("https://cdn.example.com/a/b/dua%20kata.m3u8", HlsUrl.resolve(base, "dua kata.m3u8"))
    }

    @Test fun queryOfRelativeRefIsKept() {
        assertEquals("https://cdn.example.com/a/b/v.m3u8?t=9", HlsUrl.resolve(base, "v.m3u8?t=9"))
    }
}
