// app/src/test/java/id/yomi/app/download/tracks/ExtraTrackDownloaderTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.manager.EngineConfig
import id.yomi.app.download.manager.EngineSettings
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.testutil.RoutedHttpTransport
import id.yomi.app.download.testutil.testBytes
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExtraTrackDownloaderTest {
    private lateinit var dir: File
    private val t = RoutedHttpTransport()
    private val reports = CopyOnWriteArrayList<Pair<Long, Long?>>()
    private val progress = ExtraProgress { d, tot -> reports += d to tot }

    @Before fun setUp() { dir = java.nio.file.Files.createTempDirectory("extra").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun downloader() = ExtraTrackDownloader(t, EngineConfig(initial = EngineSettings()), sleeper = { })
    private fun audio(url: String, hls: Boolean = false) = TrackSpec(TrackKind.AUDIO, url, hls, if (hls) "ts" else "m4a")
    private fun sub(url: String) = TrackSpec(TrackKind.SUBTITLE, url, false, "srt")

    @Test fun `file audio diunduh utuh dan progres dilaporkan`() = runBlocking {
        val data = testBytes(700_000)
        t.serve("https://a.com/a.m4a", data)
        val target = File(dir, "extra_audio.part")
        val r = downloader().download(audio("https://a.com/a.m4a"), emptyMap(), target, progress)
        assertEquals(ExtraResult.Completed(data.size.toLong()), r)
        assertArrayEquals(data, target.readBytes())
        assertTrue(reports.isNotEmpty())
        assertEquals(data.size.toLong(), reports.last().first)
    }

    @Test fun `subtitle kecil diunduh`() = runBlocking {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nHai\n"
        t.serveText("https://a.com/s.srt", text)
        val target = File(dir, "extra_subtitle.part")
        val r = downloader().download(sub("https://a.com/s.srt"), emptyMap(), target, progress)
        assertTrue(r is ExtraResult.Completed)
        assertEquals(text, target.readText())
    }

    @Test fun `link mati dilaporkan sebagai tidak ditemukan`() = runBlocking {
        val target = File(dir, "extra_subtitle.part")
        val r = downloader().download(sub("https://a.com/mati.srt"), emptyMap(), target, progress)
        assertTrue(r is ExtraResult.Failed)
        assertEquals(ErrorKind.NOT_FOUND, (r as ExtraResult.Failed).error.kind)
    }

    @Test fun `sisa file lama dibuang sebelum mengunduh ulang`() = runBlocking {
        t.serveText("https://a.com/s.srt", "baru")
        val target = File(dir, "extra_subtitle.part")
        target.writeText("sisa lama yang jauh lebih panjang daripada isi baru")
        downloader().download(sub("https://a.com/s.srt"), emptyMap(), target, progress)
        assertEquals("baru", target.readText())
    }

    @Test fun `header dikirim ke server`() = runBlocking {
        t.serveText("https://a.com/s.srt", "x")
        downloader().download(sub("https://a.com/s.srt"), mapOf("Referer" to "https://situs.com/"), File(dir, "e.part"), progress)
        assertTrue(t.requests.any { it.headers["Referer"] == "https://situs.com/" })
    }

    private val single = """
        #EXTM3U
        #EXTINF:10,
        #EXT-X-BYTERANGE:1000000@0
        f.ts
        #EXTINF:10,
        #EXT-X-BYTERANGE:1000000@1000000
        f.ts
        #EXT-X-ENDLIST
    """.trimIndent()

    @Test fun `audio hls satu file diunduh seperti file biasa`() = runBlocking {
        val data = testBytes(2_000_000)
        t.serveText("https://cdn.site/p/a.m3u8", single)
        t.serve("https://cdn.site/p/f.ts", data)
        val target = File(dir, "extra_audio.part")
        val r = downloader().download(audio("https://cdn.site/p/a.m3u8", hls = true), emptyMap(), target, progress)
        assertTrue(r is ExtraResult.Completed)
        assertArrayEquals(data, target.readBytes())
    }

    private fun segData(i: Int) = ByteArray(200_000 + i * 500) { (it + i * 5).toByte() }

    @Test fun `audio hls banyak segmen digabung dan folder segmen dibersihkan`() = runBlocking {
        val pl = "#EXTM3U\n" + (0 until 4).joinToString("") { "#EXTINF:4,\ns$it.ts\n" } + "#EXT-X-ENDLIST"
        t.serveText("https://cdn.site/p/a.m3u8", pl)
        for (i in 0 until 4) t.serve("https://cdn.site/p/s$i.ts", segData(i))
        val target = File(dir, "extra_audio.part")
        val r = downloader().download(audio("https://cdn.site/p/a.m3u8", hls = true), emptyMap(), target, progress)
        assertTrue(r is ExtraResult.Completed)
        assertArrayEquals((0 until 4).map { segData(it) }.reduce { a, b -> a + b }, target.readBytes())
        assertFalse(File(dir, "extra_audio.part_segments").exists())
    }

    @Test fun `audio hls dengan segmen hilang gagal`() = runBlocking {
        val pl = "#EXTM3U\n#EXTINF:4,\ns0.ts\n#EXTINF:4,\ns1.ts\n#EXT-X-ENDLIST"
        t.serveText("https://cdn.site/p/a.m3u8", pl)
        t.serve("https://cdn.site/p/s0.ts", segData(0))
        val r = downloader().download(audio("https://cdn.site/p/a.m3u8", hls = true), emptyMap(), File(dir, "extra_audio.part"), progress)
        assertTrue(r is ExtraResult.Failed)
    }

    @Test fun `playlist hls live ditolak dengan pesan`() = runBlocking {
        t.serveText("https://cdn.site/p/a.m3u8", "#EXTM3U\n#EXTINF:4,\na.ts")
        val r = downloader().download(audio("https://cdn.site/p/a.m3u8", hls = true), emptyMap(), File(dir, "extra_audio.part"), progress)
        assertTrue(r is ExtraResult.Failed)
        assertTrue((r as ExtraResult.Failed).error.message.contains("live"))
    }

    @Test fun `playlist hls mati dilaporkan gagal`() = runBlocking {
        val r = downloader().download(audio("https://cdn.site/p/mati.m3u8", hls = true), emptyMap(), File(dir, "extra_audio.part"), progress)
        assertTrue(r is ExtraResult.Failed)
    }

    @Test fun `file besar tetap memakai satu koneksi`() = runBlocking {
        val data = testBytes(20_000_000)
        t.serve("https://a.com/big.m4a", data)
        val target = File(dir, "extra_audio.part")
        val r = downloader().download(audio("https://a.com/big.m4a"), emptyMap(), target, progress)
        assertTrue(r is ExtraResult.Completed)
        assertArrayEquals(data, target.readBytes())
        assertTrue("permintaan: ${t.requests.size}", t.requests.size <= 3)
    }

    @Test fun `header ikut ke permintaan segmen`() = runBlocking {
        val pl = "#EXTM3U\n#EXTINF:4,\ns0.ts\n#EXTINF:4,\ns1.ts\n#EXT-X-ENDLIST"
        t.serveText("https://cdn.site/p/a.m3u8", pl)
        for (i in 0 until 2) t.serve("https://cdn.site/p/s$i.ts", segData(i))
        downloader().download(audio("https://cdn.site/p/a.m3u8", hls = true), mapOf("Referer" to "https://situs.com/"), File(dir, "extra_audio.part"), progress)
        val segRequests = t.requests.filter { it.url.endsWith(".ts") }
        assertTrue(segRequests.isNotEmpty())
        assertTrue(segRequests.all { it.headers["Referer"] == "https://situs.com/" })
    }
}
