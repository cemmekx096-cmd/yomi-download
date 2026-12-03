// app/src/test/java/id/yomi/app/download/hls/M3u8ParserTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3u8ParserTest {

    private val base = "https://cdn.example.site/vod/a/index.m3u8"

    private fun media(text: String, url: String = base): Pair<MediaPlaylist, List<String>> {
        val outcome = M3u8Parser.parse(text, url)
        assertTrue("diharapkan sukses: $outcome", outcome is ParseOutcome.Success)
        outcome as ParseOutcome.Success
        return (outcome.playlist as MediaPlaylist) to outcome.warnings
    }

    private fun master(text: String): Pair<MasterPlaylist, List<String>> {
        val outcome = M3u8Parser.parse(text, base)
        assertTrue("diharapkan sukses: $outcome", outcome is ParseOutcome.Success)
        outcome as ParseOutcome.Success
        return (outcome.playlist as MasterPlaylist) to outcome.warnings
    }

    private fun failure(text: String): String {
        val outcome = M3u8Parser.parse(text, base)
        assertTrue("diharapkan gagal: $outcome", outcome is ParseOutcome.Failure)
        return (outcome as ParseOutcome.Failure).message
    }

    // ------------------------------------------------------------ sampel nyata dari penyedia (dikirim pemilik proyek)

    private val sample1Url = "https://hls08.cdnvideo11.shop/hls08/13793/Ep1.v616_index.m3u8"
    private val sample1 = """
        #EXTM3U
        #EXT-X-VERSION:4
        #EXT-X-TARGETDURATION:15
        #EXT-X-MEDIA-SEQUENCE:0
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
    """.trimIndent()

    private val sample2Url = "https://hls14.supervideocdn.site/tmp1/Ep7.768bea9e-2270-4103-aad7-04ed16db82e4.m3u8"
    private val sample2 = """
        #EXTM3U
        #EXT-X-VERSION:4
        #EXT-X-TARGETDURATION:10
        #EXT-X-MEDIA-SEQUENCE:0
        #EXTINF:10.000000,
        #EXT-X-BYTERANGE:1849544@0
        Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts
        #EXTINF:5.000000,
        #EXT-X-BYTERANGE:1008808@1849544
        Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts
        #EXTINF:5.000000,
        #EXT-X-BYTERANGE:1426732@2858352
        Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts
        #EXTINF:5.000000,
        #EXT-X-BYTERANGE:1153192@4285084
        Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts
        #EXTINF:5.000000,
        #EXT-X-BYTERANGE:1419964@5438276
        Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts
        #EXTINF:10.000000,
    """.trimIndent()

    @Test fun `sampel 1 URL absolut di host lain dengan byterange`() {
        val (p, warnings) = media(sample1, sample1Url)
        assertEquals(4, p.segments.size)
        assertEquals(4, p.version)
        assertEquals(15, p.targetDurationSec)
        assertTrue(p.segments.all { it.uri == "https://hls08.streamingcdn5.site/13793/Ep1.v616_index0.ts" })
        assertEquals(ByteRange(626792, 0), p.segments[0].byteRange)
        assertEquals(ByteRange(2663584, 626792), p.segments[1].byteRange)
        assertEquals(ByteRange(1831496, 8512452), p.segments[3].byteRange)
        assertEquals(8.008011 + 4.671333 + 9.009011 + 4.045711, p.totalDurationSec, 1e-6)
        assertTrue(p.isLive) // potongan sampel tidak memuat ENDLIST
        assertTrue(warnings.any { it.contains("ENDLIST") })
    }

    @Test fun `sampel 1 rentang menyambung tanpa celah`() {
        val (p, _) = media(sample1, sample1Url)
        p.segments.zipWithNext().forEach { (a, b) -> assertEquals(a.byteRange!!.endExclusive, b.byteRange!!.offset) }
    }

    @Test fun `sampel 2 URL relatif dan EXTINF terakhir tanpa URI`() {
        val (p, warnings) = media(sample2, sample2Url)
        assertEquals(5, p.segments.size)
        val expected = "https://hls14.supervideocdn.site/tmp1/Ep7.768bea9e-2270-4103-aad7-04ed16db82e40.ts"
        assertTrue(p.segments.all { it.uri == expected })
        assertEquals(ByteRange(1419964, 5438276), p.segments[4].byteRange)
        assertTrue(warnings.any { it.contains("EXTINF terakhir") })
        assertTrue(warnings.none { it.contains("tanpa skema") })
    }

    @Test fun `sampel 2 rentang menyambung tanpa celah`() {
        val (p, _) = media(sample2, sample2Url)
        assertEquals(0L, p.segments.first().byteRange!!.offset)
        p.segments.zipWithNext().forEach { (a, b) -> assertEquals(a.byteRange!!.endExclusive, b.byteRange!!.offset) }
    }

    // ------------------------------------------------------------ media playlist

    @Test fun `playlist VOD lengkap`() {
        val (p, warnings) = media(
            """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:10
            #EXT-X-MEDIA-SEQUENCE:7
            #EXT-X-PLAYLIST-TYPE:VOD
            #EXTINF:9.5,Judul Satu
            seg1.ts
            #EXTINF:10,
            seg2.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
        )
        assertEquals(2, p.segments.size)
        assertEquals(7L, p.mediaSequence)
        assertEquals(7L, p.segments[0].sequenceNumber)
        assertEquals(8L, p.segments[1].sequenceNumber)
        assertEquals("VOD", p.playlistType)
        assertTrue(p.endList)
        assertFalse(p.isLive)
        assertEquals("https://cdn.example.site/vod/a/seg1.ts", p.segments[0].uri)
        assertEquals(9.5, p.segments[0].durationSec, 0.0)
        assertTrue(warnings.isEmpty())
    }

    @Test fun `CRLF BOM baris kosong dan spasi`() {
        val text = "﻿#EXTM3U\r\n\r\n  #EXT-X-TARGETDURATION:5  \r\n#EXTINF:5,\r\n  seg1.ts  \r\n\r\n#EXT-X-ENDLIST\r\n"
        val (p, _) = media(text)
        assertEquals(1, p.segments.size)
        assertEquals("https://cdn.example.site/vod/a/seg1.ts", p.segments[0].uri)
    }

    @Test fun `tag tak dikenal dan komentar diabaikan`() {
        val (p, _) = media("#EXTM3U\n# komentar\n#EXT-X-APA-SAJA:1\n#EXTINF:4,\nseg.ts\n#EXT-X-ENDLIST")
        assertEquals(1, p.segments.size)
    }

    @Test fun `discontinuity hanya menempel pada segmen berikutnya`() {
        val (p, _) = media("#EXTM3U\n#EXTINF:4,\na.ts\n#EXT-X-DISCONTINUITY\n#EXTINF:4,\nb.ts\n#EXTINF:4,\nc.ts\n#EXT-X-ENDLIST")
        assertEquals(listOf(false, true, false), p.segments.map { it.discontinuity })
    }

    @Test fun `byterange tanpa offset melanjutkan dari segmen sebelumnya`() {
        val (p, warnings) = media(
            "#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:100@50\nx.ts\n#EXTINF:4,\n#EXT-X-BYTERANGE:200\nx.ts\n#EXT-X-ENDLIST",
        )
        assertEquals(ByteRange(100, 50), p.segments[0].byteRange)
        assertEquals(ByteRange(200, 150), p.segments[1].byteRange)
        assertTrue(warnings.isEmpty())
    }

    @Test fun `byterange tanpa offset dan tanpa pendahulu dianggap offset nol dengan peringatan`() {
        val (p, warnings) = media("#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:100\nx.ts\n#EXT-X-ENDLIST")
        assertEquals(ByteRange(100, 0), p.segments[0].byteRange)
        assertTrue(warnings.any { it.contains("BYTERANGE") })
    }

    @Test fun `byterange tanpa offset pada sumber berbeda tidak menyambung`() {
        val (p, warnings) = media(
            "#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:100@50\na.ts\n#EXTINF:4,\n#EXT-X-BYTERANGE:30\nb.ts\n#EXT-X-ENDLIST",
        )
        assertEquals(ByteRange(30, 0), p.segments[1].byteRange)
        assertTrue(warnings.isNotEmpty())
    }

    @Test fun `byterange rusak dilewati dengan peringatan`() {
        val (p, warnings) = media("#EXTM3U\n#EXTINF:4,\n#EXT-X-BYTERANGE:abc\nx.ts\n#EXT-X-ENDLIST")
        assertNull(p.segments[0].byteRange)
        assertTrue(warnings.any { it.contains("BYTERANGE") })
    }

    @Test fun `durasi rusak dianggap nol dengan peringatan`() {
        val (p, warnings) = media("#EXTM3U\n#EXTINF:abc,\nx.ts\n#EXT-X-ENDLIST")
        assertEquals(0.0, p.segments[0].durationSec, 0.0)
        assertTrue(warnings.isNotEmpty())
    }

    @Test fun `URI tanpa EXTINF diabaikan`() {
        val (p, warnings) = media("#EXTM3U\nhantu.ts\n#EXTINF:4,\nx.ts\n#EXT-X-ENDLIST")
        assertEquals(1, p.segments.size)
        assertTrue(warnings.any { it.contains("hantu.ts") })
    }

    @Test fun `URL tanpa skema di playlist`() {
        val (p, warnings) = media("#EXTM3U\n#EXTINF:4,\n//cdn2.site/a.ts\n#EXTINF:4,\ncdn3.lain.site/b.ts\n#EXT-X-ENDLIST")
        assertEquals("https://cdn2.site/a.ts", p.segments[0].uri)
        assertEquals("https://cdn3.lain.site/b.ts", p.segments[1].uri)
        assertTrue(warnings.any { it.contains("cdn3.lain.site/b.ts") })
    }

    // ------------------------------------------------------------ enkripsi dan init segment

    @Test fun `kunci AES-128 berlaku sampai diganti atau NONE`() {
        val (p, _) = media(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key1.bin",IV=0x000102030405060708090A0B0C0D0E0F
            #EXTINF:4,
            a.ts
            #EXTINF:4,
            b.ts
            #EXT-X-KEY:METHOD=AES-128,URI="https://k.site/key2.bin"
            #EXTINF:4,
            c.ts
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:4,
            d.ts
            #EXT-X-ENDLIST
            """.trimIndent(),
        )
        val keys = p.segments.map { it.key }
        assertEquals("https://cdn.example.site/vod/a/key1.bin", keys[0]!!.uri)
        assertEquals("000102030405060708090a0b0c0d0e0f", keys[0]!!.ivHex)
        assertTrue(keys[0] === keys[1])
        assertEquals("https://k.site/key2.bin", keys[2]!!.uri)
        assertNull(keys[2]!!.ivHex)
        assertNull(keys[3])
        assertTrue(p.isEncrypted)
        assertTrue(keys[0]!!.isAes128)
    }

    @Test fun `IV bawaan dari nomor urut segmen`() {
        val key = HlsKey("AES-128", "k", null, null)
        val iv = key.ivFor(0x0102L)
        assertEquals(16, iv.size)
        assertArrayEquals(ByteArray(14) + byteArrayOf(1, 2), iv)
    }

    @Test fun `IV dari playlist dirapatkan ke kiri bila pendek`() {
        val iv = HlsKey("AES-128", "k", "abc", null).ivFor(99)
        assertArrayEquals(ByteArray(14) + byteArrayOf(0x0a, 0xbc.toByte()), iv)
    }

    @Test fun `IV lebih panjang dari 16 byte dipotong dari depan`() {
        val hex = "ff" + "00".repeat(15) + "01"
        val iv = HlsKey("AES-128", "k", hex, null).ivFor(0)
        assertEquals(16, iv.size)
        assertEquals(0x00.toByte(), iv[0])
        assertEquals(0x01.toByte(), iv[15])
    }

    @Test fun `IV tidak valid diganti IV dari nomor urut dengan peringatan`() {
        val (p, warnings) = media("#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"k\",IV=0xZZ\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST")
        assertNull(p.segments[0].key!!.ivHex)
        assertTrue(warnings.any { it.contains("IV") })
    }

    @Test fun `SAMPLE-AES tetap tercatat supaya pemanggil bisa menolaknya`() {
        val (p, _) = media("#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"k\",KEYFORMAT=\"com.apple.streamingkeydelivery\"\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST")
        val key = p.segments[0].key!!
        assertEquals("SAMPLE-AES", key.method)
        assertFalse(key.isAes128)
        assertEquals("com.apple.streamingkeydelivery", key.keyFormat)
    }

    @Test fun `init segment fMP4 berlaku untuk segmen berikutnya`() {
        val (p, _) = media(
            "#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\",BYTERANGE=\"720@0\"\n#EXTINF:4,\na.m4s\n#EXTINF:4,\nb.m4s\n#EXT-X-ENDLIST",
        )
        val map = p.segments[0].map!!
        assertEquals("https://cdn.example.site/vod/a/init.mp4", map.uri)
        assertEquals(ByteRange(720, 0), map.byteRange)
        assertTrue(p.segments[1].map === map)
    }

    @Test fun `MAP tanpa URI diabaikan`() {
        val (p, warnings) = media("#EXTM3U\n#EXT-X-MAP:BYTERANGE=\"1@0\"\n#EXTINF:4,\na.m4s\n#EXT-X-ENDLIST")
        assertNull(p.segments[0].map)
        assertTrue(warnings.isNotEmpty())
    }

    // ------------------------------------------------------------ master playlist

    private val masterText = """
        #EXTM3U
        #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Jepang",LANGUAGE="ja",DEFAULT=YES,AUTOSELECT=YES,URI="audio/ja.m3u8"
        #EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="sub",NAME="Indonesia",LANGUAGE="id",URI="https://s.site/id.m3u8"
        #EXT-X-STREAM-INF:BANDWIDTH=2500000,AVERAGE-BANDWIDTH=2000000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2",FRAME-RATE=29.97,AUDIO="aud",SUBTITLES="sub"
        720/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
        360/index.m3u8
        #EXT-X-I-FRAME-STREAM-INF:BANDWIDTH=100000,URI="iframe.m3u8"
    """.trimIndent()

    @Test fun `master playlist variant dan rendition`() {
        val (m, _) = master(masterText)
        assertEquals(2, m.variants.size)
        val v = m.variants[0]
        assertEquals("https://cdn.example.site/vod/a/720/index.m3u8", v.uri)
        assertEquals(2_500_000L, v.bandwidth)
        assertEquals(2_000_000L, v.averageBandwidth)
        assertEquals(1280, v.width)
        assertEquals(720, v.height)
        assertEquals("avc1.4d401f,mp4a.40.2", v.codecs)
        assertEquals(29.97, v.frameRate!!, 1e-9)
        assertEquals("aud", v.audioGroup)
        assertEquals("sub", v.subtitleGroup)
        assertEquals(800_000L, m.variants[1].bandwidth)
        assertNull(m.variants[1].audioGroup)
    }

    @Test fun `master rendition audio dan subtitle`() {
        val (m, _) = master(masterText)
        assertEquals(2, m.renditions.size)
        val audio = m.renditions[0]
        assertEquals(RenditionType.AUDIO, audio.type)
        assertEquals("Jepang", audio.name)
        assertEquals("ja", audio.language)
        assertEquals("https://cdn.example.site/vod/a/audio/ja.m3u8", audio.uri)
        assertTrue(audio.isDefault)
        assertTrue(audio.autoSelect)
        val sub = m.renditions[1]
        assertEquals(RenditionType.SUBTITLES, sub.type)
        assertEquals("https://s.site/id.m3u8", sub.uri)
        assertFalse(sub.isDefault)
    }

    @Test fun `STREAM-INF tanpa URI di akhir diabaikan`() {
        val (m, warnings) = master("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\na.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=2")
        assertEquals(1, m.variants.size)
        assertTrue(warnings.any { it.contains("tanpa URI") })
    }

    // ------------------------------------------------------------ gagal

    @Test fun `bukan playlist`() {
        assertTrue(failure("<html>403 Forbidden</html>").contains("#EXTM3U"))
        assertTrue(failure("").contains("#EXTM3U"))
        assertTrue(failure("   \n  ").contains("#EXTM3U"))
    }

    @Test fun `header saja tanpa isi`() {
        assertTrue(failure("#EXTM3U\n#EXT-X-VERSION:3").contains("variant"))
    }

    @Test fun `media tanpa satu pun segmen berURI`() {
        assertTrue(failure("#EXTM3U\n#EXTINF:4,\n").contains("segmen"))
    }

    @Test fun `master tanpa variant`() {
        assertTrue(failure("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\n").contains("variant"))
    }

    @Test fun `master dan media bercampur dianggap master`() {
        val outcome = M3u8Parser.parse("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\na.m3u8\n#EXTINF:4,\nb.ts", base)
        outcome as ParseOutcome.Success
        assertTrue(outcome.playlist is MasterPlaylist)
        assertNotNull(outcome.warnings.firstOrNull { it.contains("master") })
    }
}
