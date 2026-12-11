// app/src/test/java/id/yomi/app/download/manager/HttpTaskExecutorMuxTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.mux.MuxRequest
import id.yomi.app.download.mux.MuxResult
import id.yomi.app.download.mux.Muxer
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.testutil.RoutedHttpTransport
import id.yomi.app.download.testutil.testBytes
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Penggabungan ke satu mkv di ujung unduhan, dengan muxer tiruan. */
class HttpTaskExecutorMuxTest {
    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var files: FakeTaskFiles
    private lateinit var config: EngineConfig
    private val t = RoutedHttpTransport()
    private val video = testBytes(300_000)
    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")
    private val srt = "1\n00:00:01,000 --> 00:00:02,000\nHai\n"

    private class FakeMuxer(val result: MuxResult = MuxResult.Done) : Muxer {
        var request: MuxRequest? = null
        var calls = 0
        override suspend fun mux(request: MuxRequest): MuxResult {
            calls++
            this.request = request
            if (result is MuxResult.Done) request.output.writeText("MKV-HASIL")
            return result
        }
    }

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("exemux").toFile()
        store = InMemoryTaskStore()
        files = FakeTaskFiles(dir)
        config = EngineConfig(initial = EngineSettings(connectionsPerFile = 2))
        t.serve("https://a.com/v.mp4", video)
        t.serve("https://a.com/a.m4a", testBytes(50_000))
        t.serveText("https://a.com/s.srt", srt)
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun executor(m: Muxer?) =
        HttpTaskExecutor(store, files, t, config, LiveProgress(), sleeper = { }, flushIntervalMs = 20L, muxer = m)

    private fun task(vararg extras: TrackSpec) =
        store.add(status = RUNNING, extraTracks = ExtraTrackCodec.encode(extras.toList()))

    private fun outDir() = File(dir, "download/Judul")

    @Test fun `audio dan subtitle digabung jadi satu mkv tanpa file pendamping`() = runBlocking {
        val m = FakeMuxer()
        val id = task(audio, sub)
        executor(m).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(setOf("Judul - E$id.mkv"), outDir().list()!!.toSet())
        assertEquals("MKV-HASIL", File(outDir(), "Judul - E$id.mkv").readText())
        assertNotNull(m.request!!.audio)
        assertNotNull(m.request!!.subtitle)
        assertNull(store.warningOf(id))
        assertTrue(!File(dir, "tmp/$id").exists())
    }

    @Test fun `gagal menggabung kembali ke file pendamping dengan peringatan`() = runBlocking {
        val m = FakeMuxer(MuxResult.Failed("codec tidak didukung"))
        val id = task(audio, sub)
        executor(m).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(setOf("Judul - E$id.mp4", "Judul - E$id.audio.m4a", "Judul - E$id.srt"), outDir().list()!!.toSet())
        assertTrue(store.warningOf(id)!!.contains("Gagal menggabung"))
    }

    @Test fun `tanpa track tambahan muxer tidak dipanggil`() = runBlocking {
        val m = FakeMuxer()
        val id = task()
        executor(m).run(id)
        assertEquals(0, m.calls)
        assertEquals(setOf("Judul - E$id.mp4"), outDir().list()!!.toSet())
    }

    @Test fun `tanpa muxer perilaku lama tetap`() = runBlocking {
        val id = task(audio, sub)
        executor(null).run(id)
        assertEquals(setOf("Judul - E$id.mp4", "Judul - E$id.audio.m4a", "Judul - E$id.srt"), outDir().list()!!.toSet())
        assertNull(store.warningOf(id))
    }
}
