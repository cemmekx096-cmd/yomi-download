// app/src/test/java/id/yomi/app/sources/hls/HlsMasterParserTest.kt
package id.yomi.app.sources.hls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsMasterParserTest {
    private val base = "https://cdn.example.com/video/abc/master.m3u8?token=1"

    private val master = """
        #EXTM3U
        #EXT-X-VERSION:6
        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Jepang",LANGUAGE="ja",DEFAULT=YES,URI="audio/ja.m3u8"
        #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="subs",NAME="Indonesia, baku",LANGUAGE="id",DEFAULT=NO,URI="https://sub.example.com/id.m3u8"
        #EXT-X-STREAM-INF:BANDWIDTH=2800000,RESOLUTION=1280x720,CODECS="avc1.64001f,mp4a.40.2",AUDIO="aud",SUBTITLES="subs"
        720/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
        /abs/1080/index.m3u8

        #EXT-X-STREAM-INF:BANDWIDTH=800000,NAME="Rendah"
        //other.example.com/low.m3u8
    """.trimIndent()

    @Test fun parsesVariantsWithResolvedUrls() {
        val m = HlsMasterParser.parse(master, base)
        assertTrue(m.isMaster)
        assertEquals(3, m.variants.size)
        assertEquals("https://cdn.example.com/video/abc/720/index.m3u8", m.variants[0].url)
        assertEquals("https://cdn.example.com/abs/1080/index.m3u8", m.variants[1].url)
        assertEquals("https://other.example.com/low.m3u8", m.variants[2].url)
    }

    @Test fun parsesVariantAttributes() {
        val v = HlsMasterParser.parse(master, base).variants
        assertEquals(2800000L, v[0].bandwidth)
        assertEquals(1280, v[0].width)
        assertEquals(720, v[0].height)
        assertEquals("avc1.64001f,mp4a.40.2", v[0].codecs)
        assertEquals("aud", v[0].audioGroup)
        assertEquals("subs", v[0].subtitleGroup)
        assertEquals("Rendah", v[2].name)
        assertEquals(0, v[2].height)
        assertNull(v[1].audioGroup)
    }

    @Test fun parsesMediaTracks() {
        val m = HlsMasterParser.parse(master, base)
        assertEquals(1, m.media("AUDIO").size)
        val audio = m.media("audio").first()
        assertEquals("Jepang", audio.name)
        assertEquals("ja", audio.language)
        assertTrue(audio.isDefault)
        assertEquals("https://cdn.example.com/video/abc/audio/ja.m3u8", audio.url)
        val sub = m.media("SUBTITLES").first()
        assertEquals("Indonesia, baku", sub.name)
        assertFalse(sub.isDefault)
        assertEquals("https://sub.example.com/id.m3u8", sub.url)
    }

    @Test fun mediaPlaylistIsNotMaster() {
        val text = "#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:9.0,\nseg1.ts\n#EXT-X-ENDLIST\n"
        val m = HlsMasterParser.parse(text, base)
        assertFalse(m.isMaster)
        assertTrue(m.variants.isEmpty())
    }

    @Test fun handlesWindowsLineEndingsAndBom() {
        val text = "\uFEFF#EXTM3U\r\n#EXT-X-STREAM-INF:BANDWIDTH=1000,RESOLUTION=640x360\r\nlow.m3u8\r\n"
        val m = HlsMasterParser.parse(text, base)
        assertEquals(1, m.variants.size)
        assertEquals(360, m.variants[0].height)
        assertEquals("https://cdn.example.com/video/abc/low.m3u8", m.variants[0].url)
    }

    @Test fun streamInfWithoutUriLineIsDropped() {
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\n#EXT-X-STREAM-INF:BANDWIDTH=2\nb.m3u8\n"
        val m = HlsMasterParser.parse(text, base)
        assertEquals(1, m.variants.size)
        assertEquals(2L, m.variants[0].bandwidth)
    }

    @Test fun uriLineWithoutStreamInfIsIgnored() {
        val m = HlsMasterParser.parse("#EXTM3U\nlonely.m3u8\n", base)
        assertTrue(m.variants.isEmpty())
    }

    @Test fun attributeParserKeepsCommasInsideQuotes() {
        val a = HlsMasterParser.parseAttributes("""A=1,B="x,y,z",C=ok""")
        assertEquals("1", a["A"])
        assertEquals("x,y,z", a["B"])
        assertEquals("ok", a["C"])
    }

    @Test fun attributeKeysAreUppercasedAndMalformedInputDoesNotThrow() {
        assertEquals("1", HlsMasterParser.parseAttributes("bandwidth=1")["BANDWIDTH"])
        assertTrue(HlsMasterParser.parseAttributes("sembarang tanpa sama dengan").isEmpty())
        assertEquals("abc", HlsMasterParser.parseAttributes("""X="abc""")["X"])
    }

    @Test fun badResolutionIsZero() {
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1,RESOLUTION=abc\nv.m3u8\n"
        assertEquals(0, HlsMasterParser.parse(text, base).variants[0].height)
    }

    @Test fun secondUriLineAfterOneVariantIsNotAnotherVariant() {
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\na.m3u8\nb.m3u8\n"
        val m = HlsMasterParser.parse(text, base)
        assertEquals(1, m.variants.size)
        assertTrue(m.variants[0].url.endsWith("/a.m3u8"))
    }

    @Test fun averageBandwidthIsUsedWhenBandwidthMissing() {
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=777\na.m3u8\n"
        assertEquals(777L, HlsMasterParser.parse(text, base).variants[0].bandwidth)
    }
}
