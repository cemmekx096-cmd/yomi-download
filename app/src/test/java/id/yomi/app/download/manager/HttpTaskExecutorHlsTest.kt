// app/src/test/java/id/yomi/app/download/manager/HttpTaskExecutorHlsTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.FAILED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.testutil.FakeResponse
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.testutil.RoutedHttpTransport
import id.yomi.app.download.testutil.testBytes
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Jalur HLS di [HttpTaskExecutor]: playlist yang sebenarnya satu file besar diunduh seperti file biasa. */
class HttpTaskExecutorHlsTest {

    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var files: FakeTaskFiles
    private lateinit var config: EngineConfig
    private val file = testBytes(3_000_000)
    private val playlistUrl = "https://cdn.site/p/index.m3u8"
    private val fileUrl = "https://cdn.site/p/f.ts"

    private val singleFilePlaylist = """
        #EXTM3U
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

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("exechls").toFile()
        store = InMemoryTaskStore()
        files = FakeTaskFiles(dir)
        config = EngineConfig(initial = EngineSettings(connectionsPerFile = 4))
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun executor(transport: RoutedHttpTransport, linkSource: LinkSource = LinkSource { null }) =
        HttpTaskExecutor(store, files, transport, config, LiveProgress(), linkSource, sleeper = { }, flushIntervalMs = 20L)

    private fun hlsTask(type: DownloadType = DownloadType.HLS_MEDIA, url: String = playlistUrl) =
        store.add(status = RUNNING, type = type, mediaUrl = url)

    @Test fun `playlist satu file diunduh sebagai file biasa`() = runBlocking {
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, singleFilePlaylist)
        t.serve(fileUrl, file)
        val id = hlsTask()
        executor(t).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertArrayEquals(file, File(store.get(id)!!.finalUri!!).readBytes())
        assertTrue(store.plans[id]!!.chunks.size > 1) // beberapa koneksi memakai Range
        assertTrue(t.requests.any { it.url == playlistUrl })
    }

    @Test fun `master playlist memilih kualitas lalu mengunduh`() = runBlocking {
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720\n720/i.m3u8")
        t.serveText("https://cdn.site/p/720/i.m3u8", singleFilePlaylist.replace("f.ts", "../f.ts"))
        t.serve(fileUrl, file)
        val id = hlsTask(DownloadType.HLS_MASTER)
        executor(t).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertArrayEquals(file, File(store.get(id)!!.finalUri!!).readBytes())
    }

    @Test fun `playlist live ditandai gagal dengan pesan jelas`() = runBlocking {
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, "#EXTM3U\n#EXTINF:4,\na.ts")
        val id = hlsTask()
        executor(t).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("live"))
    }

    @Test fun `playlist berisi banyak segmen terpisah belum didukung`() = runBlocking {
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, "#EXTM3U\n#EXTINF:4,\na.ts\n#EXTINF:4,\nb.ts\n#EXT-X-ENDLIST")
        val id = hlsTask()
        executor(t).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("2 segmen"))
    }

    @Test fun `playlist ditolak meminta link baru sekali`() = runBlocking {
        val oldUrl = "https://old.site/p/index.m3u8"
        val t = RoutedHttpTransport()
        t.serveText(playlistUrl, singleFilePlaylist)
        t.serve(fileUrl, file)
        t.intercept = { spec -> if (spec.url == oldUrl) FakeResponse(403, emptyMap(), ByteArray(0), null) else null }
        val refreshed = AtomicInteger()
        val id = hlsTask(url = oldUrl)
        executor(t, linkSource = { refreshed.incrementAndGet(); LinkInfo(playlistUrl) }).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(1, refreshed.get())
    }

    @Test fun `playlist ditolak tanpa link baru menjadi gagal`() = runBlocking {
        val t = RoutedHttpTransport()
        t.intercept = { FakeResponse(403, emptyMap(), ByteArray(0), null) }
        val id = hlsTask()
        executor(t).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("403"))
    }

    @Test fun `link file kedaluwarsa di tengah unduhan merencanakan ulang dari playlist baru`() = runBlocking {
        val oldFile = "https://old.site/p/f.ts"
        val oldPlaylist = "https://old.site/p/index.m3u8"
        val t = RoutedHttpTransport()
        t.serveText(oldPlaylist, singleFilePlaylist)
        t.serve(oldFile, file)
        t.serveText(playlistUrl, singleFilePlaylist)
        t.serve(fileUrl, file)
        // probe (Range 0-0) lolos; potongan data di alamat lama ditolak
        t.intercept = { spec -> if (spec.url == oldFile && spec.rangeEndInclusive != 0L) FakeResponse(403, emptyMap(), ByteArray(0), null) else null }
        val refreshed = AtomicInteger()
        val id = hlsTask(url = oldPlaylist)
        executor(t, linkSource = { refreshed.incrementAndGet(); LinkInfo(playlistUrl) }).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(1, refreshed.get())
        assertArrayEquals(file, File(store.get(id)!!.finalUri!!).readBytes())
    }

    @Test fun `jaringan putus saat mengambil playlist menjadi gagal dengan pesan`() = runBlocking {
        val t = RoutedHttpTransport()
        t.intercept = { throw IOException("Connection reset") }
        val id = hlsTask()
        executor(t).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.isNotBlank())
    }
}
