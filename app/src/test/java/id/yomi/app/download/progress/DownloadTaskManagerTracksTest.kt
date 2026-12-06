// app/src/test/java/id/yomi/app/download/manager/DownloadTaskManagerTracksTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Aksi "lanjut tanpa audio/subtitle" dan pengaman Lanjutkan semua di [DownloadTaskManager]. */
class DownloadTaskManagerTracksTest {
    private class RecordingExecutor : TaskExecutor {
        val started = CopyOnWriteArrayList<Long>()
        override suspend fun run(taskId: Long) { started += taskId }
    }

    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var executor: RecordingExecutor
    private lateinit var scope: CoroutineScope
    private lateinit var manager: DownloadTaskManager

    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("mgrtracks").toFile()
        store = InMemoryTaskStore()
        executor = RecordingExecutor()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        manager = DownloadTaskManager(store, executor, EngineConfig(), FakeTaskFiles(dir), scope)
    }

    @After fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun waitUntil(what: String, cond: () -> Boolean) = runBlocking {
        repeat(150) { if (cond()) return@runBlocking; delay(20) }
        throw AssertionError("tidak tercapai: $what")
    }

    private fun waiting(kind: TrackKind = TrackKind.AUDIO): Long = runBlocking {
        val id = store.add(status = PAUSED, extraTracks = ExtraTrackCodec.encode(listOf(audio, sub)))
        store.setPendingDecision(id, kind)
        id
    }

    @Test fun `lanjut tanpa audio membuang audio mencatat peringatan dan menjalankan lagi`() = runBlocking {
        val id = waiting(TrackKind.AUDIO)
        assertTrue(manager.continueWithoutTrack(id))
        waitUntil("tugas dijalankan") { executor.started.contains(id) }
        assertEquals(RUNNING, store.statusOf(id))
        assertEquals(ExtraTrackCodec.encode(listOf(sub)), store.extraOf(id))
        assertNull(store.pendingOf(id))
        assertEquals("Audio dilewati atas pilihanmu.", store.warningOf(id))
    }

    @Test fun `lanjut tanpa subtitle membuang subtitle saja`() = runBlocking {
        val id = waiting(TrackKind.SUBTITLE)
        assertTrue(manager.continueWithoutTrack(id))
        assertEquals(ExtraTrackCodec.encode(listOf(audio)), store.extraOf(id))
        assertEquals("Subtitle dilewati atas pilihanmu.", store.warningOf(id))
    }

    @Test fun `tanpa keputusan menunggu tidak ada yang berubah`() = runBlocking {
        val id = store.add(status = PAUSED, extraTracks = ExtraTrackCodec.encode(listOf(audio)))
        assertFalse(manager.continueWithoutTrack(id))
        assertEquals(PAUSED, store.statusOf(id))
        assertEquals(ExtraTrackCodec.encode(listOf(audio)), store.extraOf(id))
    }

    @Test fun `tugas yang tidak dijeda atau tidak ada ditolak`() = runBlocking {
        val id = store.add(status = DownloadStatus.QUEUED, extraTracks = ExtraTrackCodec.encode(listOf(audio)))
        store.setPendingDecision(id, TrackKind.AUDIO)
        assertFalse(manager.continueWithoutTrack(id))
        assertEquals(ExtraTrackCodec.encode(listOf(audio)), store.extraOf(id))
        assertFalse(manager.continueWithoutTrack(999L))
    }

    @Test fun `Lanjutkan semua melewati tugas yang menunggu pilihan`() = runBlocking {
        val waitingId = waiting()
        val plainId = store.add(status = PAUSED)
        manager.resumeAll()
        waitUntil("tugas biasa jalan") { executor.started.contains(plainId) }
        assertEquals(PAUSED, store.statusOf(waitingId))
        assertFalse(executor.started.contains(waitingId))
        assertEquals(TrackKind.AUDIO, store.pendingOf(waitingId))
    }

    @Test fun `Lanjut biasa pada tugas menunggu berarti coba lagi dengan track yang sama`() = runBlocking {
        val id = waiting()
        manager.resume(id)
        waitUntil("tugas dijalankan") { executor.started.contains(id) }
        assertEquals(ExtraTrackCodec.encode(listOf(audio, sub)), store.extraOf(id))
    }
}
