// app/src/test/java/id/yomi/app/download/manager/TestTaskBuilderTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.repository.NewTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestTaskBuilderTest {

    private fun ok(url: String, headers: String = "", mode: TestMode = TestMode.AUTO, now: Long = 1000L): NewTask {
        val r = TestTaskBuilder.build(url, headers, mode, now)
        assertTrue("diharapkan Ok untuk $url, dapat ${(r as? TestTaskResult.Invalid)?.message}", r is TestTaskResult.Ok)
        return (r as TestTaskResult.Ok).task
    }

    private fun invalid(url: String, headers: String = ""): String {
        val r = TestTaskBuilder.build(url, headers, TestMode.AUTO, 1L)
        assertTrue("diharapkan Invalid untuk '$url'", r is TestTaskResult.Invalid)
        return (r as TestTaskResult.Invalid).message
    }

    @Test fun `link mp4 menjadi unduhan file biasa`() {
        val t = ok("https://cdn.site/v/film.mp4")
        assertEquals(DownloadType.HTTP_RANGE, t.type)
        assertEquals("mp4", t.outputExtension)
        assertEquals("film", t.episodeTitle)
        assertEquals("https://cdn.site/v/film.mp4", t.mediaUrl)
    }

    @Test fun `link m3u8 menjadi HLS dengan hasil ts`() {
        val t = ok("https://hls22.cdnvideo11.shop/master/k6svTUsUWFJ4vvM6CHk.m3u8")
        assertEquals(DownloadType.HLS_MEDIA, t.type)
        assertEquals("ts", t.outputExtension)
        assertEquals("k6svTUsUWFJ4vvM6CHk", t.episodeTitle)
    }

    @Test fun `query dan fragmen tidak memengaruhi deteksi`() {
        assertEquals(DownloadType.HLS_MEDIA, ok("https://a.b/x/i.m3u8?token=abc.mp4#t").type)
        assertEquals("mp4", ok("https://a.b/x/f.mp4?sig=1.m3u8").outputExtension)
    }

    @Test fun `mode HLS dan FILE mengalahkan tebakan ekstensi`() {
        assertEquals(DownloadType.HLS_MEDIA, ok("https://a.b/stream/12345", mode = TestMode.HLS).type)
        assertEquals("ts", ok("https://a.b/stream/12345", mode = TestMode.HLS).outputExtension)
        assertEquals(DownloadType.HTTP_RANGE, ok("https://a.b/x/i.m3u8", mode = TestMode.FILE).type)
    }

    @Test fun `ekstensi tidak jelas atau berbahaya memakai mp4`() {
        assertEquals("mp4", ok("https://a.b/download").outputExtension)
        assertEquals("mp4", ok("https://a.b/get.php?id=1").outputExtension)
        assertEquals("mp4", ok("https://a.b/x/file.verylongext").outputExtension)
        assertEquals("mp4", ok("https://a.b/").outputExtension)
        assertEquals("mkv", ok("https://a.b/x/Film.MKV").outputExtension)
        assertEquals("zip", ok("https://a.b/x/data.zip").outputExtension)
    }

    @Test fun `nama umum memakai host`() {
        assertEquals("cdn.site - index", ok("https://cdn.site/p/index.m3u8").episodeTitle)
        assertEquals("cdn.site", ok("https://cdn.site/").episodeTitle)
        assertEquals("cdn.site", ok("https://cdn.site").episodeTitle)
    }

    @Test fun `link tanpa skema dilengkapi https`() {
        val t = ok("cdn.site/v/film.mp4")
        assertEquals("https://cdn.site/v/film.mp4", t.mediaUrl)
    }

    @Test fun `link tidak valid ditolak dengan pesan`() {
        assertTrue(invalid("").contains("Link"))
        assertTrue(invalid("tidak valid dengan spasi").contains("Link"))
        assertTrue(invalid("ftp://a.b/x.mp4").contains("Link"))
    }

    @Test fun `episodeId unik per waktu`() {
        assertEquals("uji-1000", ok("https://a.b/x.mp4", now = 1000).episodeId)
        assertTrue(ok("https://a.b/x.mp4", now = 1000).episodeId != ok("https://a.b/x.mp4", now = 1001).episodeId)
    }

    @Test fun `header dibaca satu per baris`() {
        val t = ok("https://a.b/x.mp4", headers = "Referer: https://situs.com/\n\n  User-Agent :  Uji/1.0  \n")
        assertEquals(mapOf("Referer" to "https://situs.com/", "User-Agent" to "Uji/1.0"), t.headers)
    }

    @Test fun `nilai header boleh memuat titik dua`() {
        assertEquals("https://situs.com:8080/", ok("https://a.b/x.mp4", headers = "Referer: https://situs.com:8080/").headers["Referer"])
    }

    @Test fun `nama header sama terakhir menang`() {
        assertEquals("2", ok("https://a.b/x.mp4", headers = "X-A: 1\nX-A: 2").headers["X-A"])
    }

    @Test fun `header rusak ditolak dengan nomor baris`() {
        assertTrue(invalid("https://a.b/x.mp4", "Referer: ok\ntanpa titik dua").contains("baris 2"))
        assertTrue(invalid("https://a.b/x.mp4", ": nilai").contains("baris 1"))
        assertTrue(invalid("https://a.b/x.mp4", "Nama:").contains("baris 1"))
        assertTrue(invalid("https://a.b/x.mp4", "Nama Dengan Spasi: x").contains("baris 1"))
    }

    @Test fun `tanpa header menghasilkan peta kosong`() {
        assertTrue(ok("https://a.b/x.mp4", headers = "  \n \n").headers.isEmpty())
    }

    @Test fun `task langsung antre tanpa penyedia`() {
        val t = ok("https://a.b/x.mp4")
        assertTrue(t.startImmediately)
        assertEquals(null, t.providerId)
        assertEquals("Uji Unduh", t.seriesTitle)
    }
}
