// app/src/test/java/id/yomi/app/download/manager/HttpTaskExecutorTracksTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.testutil.RoutedHttpTransport
import id.yomi.app.download.testutil.testBytes
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Task multi-track end to end: audio, subtitle, lalu video, dengan file pendamping di folder judul. */
class HttpTaskExecutorTracksTest {
    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var files: FakeTaskFiles
    private lateinit var config: EngineConfig
    private val live = LiveProgress()
    private val t = RoutedHttpTransport()

    private val video = testBytes(900_000)
    private val audioData = testBytes(200_000)
    private val srt = "1\n00:00:01,000 --> 00:00:02,000\nHai\n"
    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("exetracks").toFile()
        store = InMemoryTaskStore()
        files = FakeTaskFiles(dir)
        config = EngineConfig(initial = EngineSettings(connectionsPerFile = 2))
        t.serve("https://a.com/v.mp4", video)
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun executor() = HttpTaskExecutor(store, files, t, config, live, sleeper = { }, flushIntervalMs = 20L)

    private fun task(vararg extras: TrackSpec) =
        store.add(status = RUNNING, extraTracks = ExtraTrackCodec.encode(extras.toList()))

    private fun outDir() = File(dir, "download/Judul")

    private fun resumeAfterDecision(id: Long) = runBlocking {
        store.transition(id, DownloadStatus.QUEUED)
        store.transition(id, RUNNING)
    }

    @Test fun `video audio dan subtitle selesai dengan file pendamping`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        t.serveText("https://a.com/s.srt", srt)
        val id = task(audio, sub)
        executor().run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(setOf("Judul - E1.mp4", "Judul - E1.audio.m4a", "Judul - E1.srt"), outDir().list()!!.toSet())
        assertArrayEquals(video, File(outDir(), "Judul - E1.mp4").readBytes())
        assertArrayEquals(audioData, File(outDir(), "Judul - E1.audio.m4a").readBytes())
        assertEquals(srt, File(outDir(), "Judul - E1.srt").readText())
        assertNull(store.warningOf(id))
        assertFalse(File(dir, "tmp/$id").exists())
    }

    @Test fun `urutan unduh audio lalu subtitle lalu video`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        t.serveText("https://a.com/s.srt", srt)
        executor().run(task(audio, sub))
        val order = t.requests.map { it.url }.distinct()
        assertEquals(listOf("https://a.com/a.m4a", "https://a.com/s.srt", "https://a.com/v.mp4"), order)
    }

    @Test fun `saat video mulai progres sudah memuat track tambahan dan fasenya Video`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        t.serveText("https://a.com/s.srt", srt)
        var phase: String? = null
        var done = -1L
        t.intercept = { spec ->
            if (spec.url == "https://a.com/v.mp4" && phase == null) {
                val snap = live.snapshot(1)
                phase = snap?.phase
                done = snap?.bytesDone ?: -2
            }
            null
        }
        executor().run(task(audio, sub))
        assertEquals("Video", phase)
        assertEquals(audioData.size.toLong() + srt.length, done)
    }

    @Test fun `audio mati menjeda tugas dan video belum disentuh`() = runBlocking {
        t.serveText("https://a.com/s.srt", srt)
        val id = task(audio, sub)
        executor().run(id)

        assertEquals(PAUSED, store.statusOf(id))
        assertEquals(TrackKind.AUDIO, store.pendingOf(id))
        assertTrue(store.errorOf(id)!!.startsWith("Audio gagal diunduh"))
        assertTrue(t.requests.none { it.url == "https://a.com/v.mp4" })
    }

    @Test fun `lanjut tanpa audio menyelesaikan video dan subtitle dengan peringatan`() = runBlocking {
        t.serveText("https://a.com/s.srt", srt)
        val id = task(audio, sub)
        executor().run(id)
        assertTrue(store.dropExtraTrack(id, TrackKind.AUDIO, "Audio dilewati atas pilihanmu."))
        assertNull(store.pendingOf(id))
        resumeAfterDecision(id)
        executor().run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(setOf("Judul - E1.mp4", "Judul - E1.srt"), outDir().list()!!.toSet())
        assertEquals("Audio dilewati atas pilihanmu.", store.warningOf(id))
    }

    @Test fun `coba lagi setelah link diperbaiki tidak mengunduh ulang track yang sudah selesai`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        val id = task(audio, sub) // subtitle belum tersedia: 404
        executor().run(id)
        assertEquals(PAUSED, store.statusOf(id))
        assertEquals(TrackKind.SUBTITLE, store.pendingOf(id))
        val audioRequests = t.requests.count { it.url == "https://a.com/a.m4a" }

        t.serveText("https://a.com/s.srt", srt)
        resumeAfterDecision(id)
        executor().run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(audioRequests, t.requests.count { it.url == "https://a.com/a.m4a" })
        assertEquals(3, outDir().list()!!.size)
    }

    @Test fun `subtitle mati lalu lanjut tanpa subtitle`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        val id = task(audio, sub)
        executor().run(id)
        store.dropExtraTrack(id, TrackKind.SUBTITLE, "Subtitle dilewati atas pilihanmu.")
        resumeAfterDecision(id)
        executor().run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(setOf("Judul - E1.mp4", "Judul - E1.audio.m4a"), outDir().list()!!.toSet())
        assertEquals("Subtitle dilewati atas pilihanmu.", store.warningOf(id))
    }

    @Test fun `video mati setelah track tambahan selesai menggagalkan tugas`() = runBlocking {
        t.routes.remove("https://a.com/v.mp4")
        t.serve("https://a.com/a.m4a", audioData)
        val id = task(audio)
        executor().run(id)
        assertEquals(DownloadStatus.FAILED, store.statusOf(id))
        assertNull(store.pendingOf(id))
    }

    @Test fun `tugas biasa tanpa track tambahan tidak berubah`() = runBlocking {
        val id = store.add(status = RUNNING)
        executor().run(id)
        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(listOf("Judul - E1.mp4"), outDir().list()!!.toList())
        assertEquals(listOf("https://a.com/v.mp4"), t.requests.map { it.url }.distinct())
    }

    @Test fun `dibatalkan saat mengunduh track tambahan tidak mengubah status`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        t.intercept = { Thread.sleep(400); null }
        val id = task(audio)
        val run = launch(Dispatchers.Default) { executor().run(id) }
        delay(100)
        run.cancelAndJoin()
        assertEquals(RUNNING, store.statusOf(id))
        assertNull(store.pendingOf(id))
    }

    private fun executorCapturing(sink: (LiveSnapshot?) -> Unit) = HttpTaskExecutor(
        store, files, t, config, live, sleeper = { }, flushIntervalMs = 20L,
        onCompleted = { task, _ -> sink(live.snapshot(task.id)) },
    )

    @Test fun `progres akhir task multi-track menjumlahkan semua track`() = runBlocking {
        t.serve("https://a.com/a.m4a", audioData)
        t.serveText("https://a.com/s.srt", srt)
        var snap: LiveSnapshot? = null
        executorCapturing { snap = it }.run(task(audio, sub))
        assertEquals(COMPLETED, store.statusOf(1))
        assertEquals(audioData.size.toLong() + srt.length + video.size, snap!!.bytesDone)
        assertEquals(audioData.size.toLong() + srt.length + video.size, snap!!.bytesTotal)
    }

    @Test fun `setelah semua track tambahan dibuang progres kembali seperti tugas biasa`() = runBlocking {
        val id = task(audio) // audio mati
        executor().run(id)
        assertEquals(TrackKind.AUDIO, store.pendingOf(id))
        store.dropExtraTrack(id, TrackKind.AUDIO, "Audio dilewati atas pilihanmu.")
        resumeAfterDecision(id)
        var snap: LiveSnapshot? = null
        executorCapturing { snap = it }.run(id)
        assertEquals(COMPLETED, store.statusOf(id))
        assertNull(snap!!.phase)
        assertEquals(video.size.toLong(), snap!!.bytesTotal)
    }
}
