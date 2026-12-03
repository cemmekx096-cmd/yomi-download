// app/src/test/java/id/yomi/app/download/hls/SingleFileHlsTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SingleFileHlsTest {

    private fun parse(text: String, url: String): MediaPlaylist =
        (M3u8Parser.parse(text, url) as ParseOutcome.Success).playlist as MediaPlaylist

    private fun seg(i: Int, uri: String = "https://a.site/f.ts", range: ByteRange?, key: HlsKey? = null, map: HlsMap? = null) =
        HlsSegment(i, i.toLong(), uri, 4.0, range, key, map, false)

    private fun list(vararg s: HlsSegment) = MediaPlaylist(4, 10, 0, true, null, s.toList())

    // ------------------------------------------------------------ sampel nyata

    @Test fun `sampel 1 dari penyedia adalah satu file`() {
        val p = parse(
            """
            #EXTM3U
            #EXT-X-VERSION:4
            #EXTINF:8.008011,
            #EXT-X-BYTERANGE:626792@0
            https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts
            #EXTINF:4.671333,
            #EXT-X-BYTERANGE:2663584@626792
            https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts
            #EXTINF:9.009011,
            #EXT-X-BYTERANGE:5222076@3290376
            https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts
            #EXTINF:4.045711,
            #EXT-X-BYTERANGE:1831496@8512452
            https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://hls08.cdnvideo11.shop/hls08/13793/Ep1.v616_index.m3u8",
        )
        val single = SingleFileAnalysis.find(p)
        assertNotNull(single)
        assertEquals("https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts", single!!.uri)
        assertEquals(8_512_452L + 1_831_496L, single.totalBytes)
        assertEquals(4, single.segmentCount)
    }

    @Test fun `sampel 2 dengan URL relatif adalah satu file`() {
        val p = parse(
            """
            #EXTM3U
            #EXTINF:10.0,
            #EXT-X-BYTERANGE:1849544@0
            Ep7.abc0.ts
            #EXTINF:5.0,
            #EXT-X-BYTERANGE:1008808@1849544
            Ep7.abc0.ts
            #EXTINF:5.0,
            #EXT-X-BYTERANGE:1426732@2858352
            Ep7.abc0.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
            "https://hls14.supervideocdn.site/tmp1/Ep7.abc.m3u8",
        )
        val single = SingleFileAnalysis.find(p)!!
        assertEquals("https://hls14.supervideocdn.site/tmp1/Ep7.abc0.ts", single.uri)
        assertEquals(2_858_352L + 1_426_732L, single.totalBytes)
        assertEquals(20.0, single.durationSec, 1e-9)
    }

    // ------------------------------------------------------------ bukan satu file

    @Test fun `byterange tanpa offset yang menyambung tetap satu file`() {
        val p = parse(
            "#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:100@0\nx.ts\n#EXTINF:4,\n#EXT-X-BYTERANGE:50\nx.ts\n#EXT-X-ENDLIST",
            "https://a.site/p.m3u8",
        )
        assertEquals(150L, SingleFileAnalysis.find(p)!!.totalBytes)
    }

    @Test fun `segmen tanpa byterange`() {
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 0)), seg(1, range = null))))
    }

    @Test fun `sumber berbeda`() {
        assertNull(
            SingleFileAnalysis.find(
                list(seg(0, range = ByteRange(10, 0)), seg(1, uri = "https://a.site/lain.ts", range = ByteRange(10, 10))),
            ),
        )
    }

    @Test fun `tidak mulai dari nol`() {
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 5)))))
    }

    @Test fun `ada celah`() {
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 0)), seg(1, range = ByteRange(10, 11)))))
    }

    @Test fun `tumpang tindih`() {
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 0)), seg(1, range = ByteRange(10, 9)))))
    }

    @Test fun `panjang nol`() {
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(0, 0)))))
    }

    @Test fun `terenkripsi bukan satu file biasa`() {
        val key = HlsKey("AES-128", "k", null, null)
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 0), key = key))))
    }

    @Test fun `punya init segment bukan satu file biasa`() {
        val map = HlsMap("https://a.site/init.mp4", null)
        assertNull(SingleFileAnalysis.find(list(seg(0, range = ByteRange(10, 0), map = map))))
    }

    @Test fun `tanpa segmen`() {
        assertNull(SingleFileAnalysis.find(list()))
    }
}
