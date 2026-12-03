// app/src/test/java/id/yomi/app/download/hls/HlsPlannerTest.kt
package id.yomi.app.download.hls

import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.testutil.FakeResponse
import id.yomi.app.download.testutil.RoutedHttpTransport
import id.yomi.app.download.testutil.testBytes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsPlannerTest {

    private val headers = mapOf("Referer" to "https://situs.example/")
    private val playlistUrl = "https://cdn.site/p/index.m3u8"
    private val fileUrl = "https://cdn.site/p/f.ts"
    private val file = testBytes(3_000_000)

    /** Playlist satu file: tiga rentang 1.000.000 byte dari f.ts. */
    private val singleFilePlaylist = """
        #EXTM3U
        #EXT-X-VERSION:4
        #EXTINF:10,
        #EXT-X-BYTERANGE:1000000@0
        f.ts
        #EXTINF:10,
        #EXT-X-BYTERANGE:1000000@1000000
        f.ts
        #EXTINF:10,
        #EXT-X-BYTERANGE:1000000@2000000
        f.ts
        #EXT-X-ENDLIST
    """.trimIndent()

    private fun plan(
        transport: RoutedHttpTransport,
        chooser: (MasterPlaylist) -> HlsVariant? = HlsPlanner::bestVariant,
    ): HlsPlan = runBlocking { HlsPlanner(transport, chooser = chooser).plan(LinkInfo(playlistUrl, headers)) }

    private fun transport(playlist: String, fileData: ByteArray? = file) = RoutedHttpTransport().also {
        it.serveText(playlistUrl, playlist)
        if (fileData != null) it.serve(fileUrl, fileData)
    }

    @Test fun `playlist satu file dengan ukuran cocok`() {
        val t = transport(singleFilePlaylist)
        val result = plan(t) as HlsPlan.SingleFile
        assertEquals(fileUrl, result.link.url)
        assertEquals(3_000_000L, result.totalBytes)
        assertEquals(3, result.segmentCount)
        assertEquals(30.0, result.durationSec, 1e-9)
    }

    @Test fun `header diteruskan ke playlist dan file`() {
        val t = transport(singleFilePlaylist)
        val result = plan(t) as HlsPlan.SingleFile
        assertEquals(headers, result.link.headers)
        assertTrue(t.requests.all { it.headers["Referer"] == "https://situs.example/" })
        assertEquals(2, t.requests.size) // playlist dan probe file
    }

    @Test fun `ukuran file berbeda jatuh ke per segmen`() {
        val t = transport(singleFilePlaylist, fileData = testBytes(3_100_000))
        val result = plan(t) as HlsPlan.PerSegment
        assertEquals(3, result.playlist.segments.size)
        assertEquals(playlistUrl, result.playlistLink.url)
    }

    @Test fun `segmen berupa file terpisah adalah per segmen tanpa probe`() {
        val t = transport("#EXTM3U\n#EXTINF:4,\na.ts\n#EXTINF:4,\nb.ts\n#EXT-X-ENDLIST", fileData = null)
        assertTrue(plan(t) is HlsPlan.PerSegment)
        assertEquals(1, t.requests.size)
    }

    @Test fun `master memilih kualitas tertinggi lalu satu file`() {
        val t = RoutedHttpTransport()
        t.serveText(
            playlistUrl,
            "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\n360/i.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720\n720/i.m3u8",
        )
        t.serveText("https://cdn.site/p/720/i.m3u8", singleFilePlaylist.replace("f.ts", "../f.ts"))
        t.serve(fileUrl, file)
        val result = plan(t) as HlsPlan.SingleFile
        assertEquals(fileUrl, result.link.url)
        assertTrue(t.requests.none { it.url.contains("360") })
    }

    @Test fun `pemilih kualitas bisa diganti`() {
        val t = RoutedHttpTransport()
        t.serveText(
            playlistUrl,
            "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\n360/i.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720\n720/i.m3u8",
        )
        t.serveText("https://cdn.site/p/360/i.m3u8", "#EXTM3U\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST")
        val result = plan(t, chooser = { m -> m.variants.minByOrNull { it.height ?: 0 } })
        assertTrue(result is HlsPlan.PerSegment)
        assertEquals("https://cdn.site/p/360/i.m3u8", (result as HlsPlan.PerSegment).playlistLink.url)
    }

    @Test fun `master dengan audio terpisah ditolak`() {
        val t = RoutedHttpTransport()
        t.serveText(
            playlistUrl,
            "#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",NAME=\"ja\",URI=\"audio.m3u8\"\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=1,AUDIO=\"a\"\nv.m3u8",
        )
        val result = plan(t) as HlsPlan.Rejected
        assertTrue(result.message.contains("audio"))
    }

    @Test fun `master tanpa grup audio terpisah tidak ditolak karena audio`() {
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nv.m3u8")
        t.serveText("https://cdn.site/p/v.m3u8", "#EXTM3U\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST")
        assertTrue(plan(t) is HlsPlan.PerSegment)
    }

    @Test fun `playlist live ditolak`() {
        val t = transport("#EXTM3U\n#EXTINF:4,\na.ts", fileData = null)
        val result = plan(t) as HlsPlan.Rejected
        assertTrue(result.message.contains("live"))
    }

    @Test fun `isi bukan playlist ditolak`() {
        val t = transport("<html>403</html>", fileData = null)
        val result = plan(t) as HlsPlan.Rejected
        assertTrue(result.message.contains("#EXTM3U"))
    }

    @Test fun `playlist terlalu besar ditolak`() {
        val big = "#EXTM3U\n" + "#EXTINF:4,\nseg.ts\n".repeat(300_000)
        val result = plan(transport(big, fileData = null)) as HlsPlan.Rejected
        assertTrue(result.message.contains("terlalu besar"))
    }

    @Test fun `403 pada playlist adalah link kedaluwarsa`() {
        val t = RoutedHttpTransport()
        t.intercept = { FakeResponse(403, emptyMap(), ByteArray(0), null) }
        val result = plan(t) as HlsPlan.Failed
        assertEquals(ErrorKind.LINK_EXPIRED, result.error.kind)
    }

    @Test fun `404 pada playlist`() {
        val result = plan(RoutedHttpTransport()) as HlsPlan.Failed
        assertEquals(ErrorKind.NOT_FOUND, result.error.kind)
    }

    @Test fun `file tidak ada saat probe`() {
        val t = transport(singleFilePlaylist, fileData = null)
        val result = plan(t) as HlsPlan.Failed
        assertEquals(ErrorKind.NOT_FOUND, result.error.kind)
    }

    @Test fun `AES-128 per segmen lolos kebijakan dan bukan satu file`() {
        val t = transport("#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"k\"\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST", fileData = null)
        assertTrue(plan(t) is HlsPlan.PerSegment)
    }

    @Test fun `SAMPLE-AES ditolak`() {
        val t = transport("#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"k\"\n#EXTINF:4,\na.ts\n#EXT-X-ENDLIST", fileData = null)
        assertTrue((plan(t) as HlsPlan.Rejected).message.contains("SAMPLE-AES"))
    }
}
