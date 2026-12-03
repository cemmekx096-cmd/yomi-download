// app/src/test/java/id/yomi/app/download/hls/UrlTypeDetectorTest.kt
package id.yomi.app.download.hls

import id.yomi.app.download.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlTypeDetectorTest {

    private fun detect(
        url: String = "https://a.site/x",
        contentType: String? = null,
        head: String? = null,
        ranges: Boolean? = null,
        length: Long? = null,
        forced: DownloadType? = null,
    ) = UrlTypeDetector.detect(DetectionInput(url, contentType, head, ranges, length, forced))

    @Test fun `isi playlist media`() {
        val d = detect(head = "#EXTM3U\n#EXT-X-VERSION:4\n#EXTINF:4,\nseg.ts")
        assertEquals(DownloadType.HLS_MEDIA, d.type)
        assertTrue(d.confident)
    }

    @Test fun `isi playlist master`() {
        val d = detect(head = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\na.m3u8")
        assertEquals(DownloadType.HLS_MASTER, d.type)
        assertTrue(d.confident)
    }

    @Test fun `BOM dan spasi di depan isi diabaikan`() {
        assertEquals(DownloadType.HLS_MASTER, detect(head = "﻿ \n#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\na").type)
    }

    @Test fun `isi menang atas Content-Type dan ekstensi`() {
        val d = detect(url = "https://a.site/x.m3u8", contentType = "application/vnd.apple.mpegurl", head = "<html>Forbidden</html>")
        assertEquals(DownloadType.HTTP_SINGLE, d.type)
        assertTrue(d.reason.contains("bukan playlist"))
    }

    @Test fun `isi playlist menang atas Content-Type video`() {
        assertEquals(DownloadType.HLS_MEDIA, detect(contentType = "video/mp4", head = "#EXTM3U\n#EXTINF:4,\na.ts").type)
    }

    @Test fun `Content-Type HLS tanpa isi adalah tebakan`() {
        for (ct in listOf("application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/mpegurl", "audio/x-mpegurl")) {
            val d = detect(contentType = ct)
            assertEquals(ct, DownloadType.HLS_MEDIA, d.type)
            assertFalse(ct, d.confident)
        }
    }

    @Test fun `ekstensi m3u8 tanpa isi adalah tebakan`() {
        val d = detect(url = "https://a.site/p/index.m3u8?token=abc#x")
        assertEquals(DownloadType.HLS_MEDIA, d.type)
        assertFalse(d.confident)
        assertEquals(DownloadType.HLS_MEDIA, detect(url = "https://a.site/INDEX.M3U8").type)
    }

    @Test fun `ekstensi hanya dilihat pada path bukan pada query`() {
        assertEquals(DownloadType.HTTP_SINGLE, detect(url = "https://a.site/video.mp4?next=x.m3u8").type)
    }

    @Test fun `file biasa dengan Range dan ukuran`() {
        val d = detect(url = "https://a.site/v.mp4", contentType = "video/mp4", ranges = true, length = 1_000_000)
        assertEquals(DownloadType.HTTP_RANGE, d.type)
        assertTrue(d.confident)
    }

    @Test fun `file biasa tanpa Range atau tanpa ukuran memakai satu koneksi`() {
        assertEquals(DownloadType.HTTP_SINGLE, detect(ranges = false, length = 1000).type)
        assertEquals(DownloadType.HTTP_SINGLE, detect(ranges = true, length = null).type)
        assertEquals(DownloadType.HTTP_SINGLE, detect(ranges = true, length = 0).type)
        assertEquals(DownloadType.HTTP_SINGLE, detect(ranges = null, length = 1000).type)
    }

    @Test fun `pilihan paksa mengalahkan semuanya`() {
        val d = detect(head = "#EXTM3U\n#EXTINF:4,\na.ts", forced = DownloadType.HTTP_SINGLE)
        assertEquals(DownloadType.HTTP_SINGLE, d.type)
        assertTrue(d.confident)
    }

    @Test fun `isi kosong dianggap belum dibaca`() {
        assertEquals(DownloadType.HLS_MEDIA, detect(url = "https://a.site/a.m3u8", head = "").type)
    }
}
