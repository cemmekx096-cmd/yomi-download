// app/src/test/java/id/yomi/app/download/manager/DownloadTaskManagerTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.FAILED
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.QUEUED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Pelaksana palsu: tiap task menunggu sampai tes memanggil [finish]. */
private class ControlledExecutor(private val store: InMemoryTaskStore) : TaskExecutor {
    val started = CopyOnWriteArrayList<Long>()
    val cancelled = CopyOnWriteArrayList<Long>()
    private val gates = ConcurrentHashMap<Long, CompletableDeferred<String>>()

    private fun gate(id: Long) = gates.getOrPut(id) { CompletableDeferred() }

    override suspend fun run(taskId: Long) {
        val g = gate(taskId) // dibuat sebelum dicatat mulai, supaya finish() dari tes tidak balapan
        started += taskId
        val outcome = try {
            g.await()
        } catch (e: CancellationException) {
            cancelled += taskId
            throw e
        }
        gates.remove(taskId, g) // gerbang yang sudah dipakai dibuang; run berikutnya membuat yang baru
        when (outcome) {
            "done" -> store.markCompleted(taskId, "/hasil/$taskId.mp4", 1)
            "fail" -> store.transition(taskId, FAILED, "gagal")
            "boom" -> throw IllegalStateException("meledak")
        }
    }

    /** Aman dipanggil sebelum atau sesudah run mencapai gerbangnya. */
    fun finish(id: Long, outcome: String = "done") {
        gate(id).complete(outcome)
    }
}

class DownloadTaskManagerTest {

    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var executor: ControlledExecutor
    private lateinit var files: FakeTaskFiles
    private lateinit var config: EngineConfig
    private lateinit var scope: CoroutineScope
    private lateinit var manager: DownloadTaskManager

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("mgr").toFile()
        store = InMemoryTaskStore()
        executor = ControlledExecutor(store)
        files = FakeTaskFiles(dir)
        config = EngineConfig(initial = EngineSettings(maxConcurrentTasks = 2))
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        manager = DownloadTaskManager(store, executor, config, files, scope)
    }

    @After fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun waitUntil(message: String = "kondisi", timeoutMs: Long = 3000, condition: () -> Boolean) = runBlocking {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Waktu habis menunggu: $message")
            delay(5)
        }
    }

    private fun statuses() = store.ids().associateWith { store.statusOf(it) }

    @Test fun `hanya sebanyak batas yang berjalan`() = runBlocking {
        val ids = List(4) { store.add() }
        manager.kick()
        waitUntil("dua mulai") { executor.started.size == 2 }
        delay(50)
        assertEquals(setOf(ids[0], ids[1]), executor.started.toSet())
        assertEquals(listOf(RUNNING, RUNNING, QUEUED, QUEUED), ids.map { store.statusOf(it) })
    }

    @Test fun `selesai satu langsung mulai berikutnya`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        executor.finish(ids[0])
        waitUntil("task ketiga mulai") { ids[2] in executor.started }
        assertEquals(COMPLETED, store.statusOf(ids[0]))
        assertEquals(RUNNING, store.statusOf(ids[2]))
    }

    @Test fun `pause task berjalan menghentikannya dan memulai berikutnya`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.pause(ids[0])
        assertEquals(PAUSED, store.statusOf(ids[0]))
        assertTrue(ids[0] in executor.cancelled)
        waitUntil("task ketiga mulai") { ids[2] in executor.started }
    }

    @Test fun `pause task antre tidak pernah memulainya`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.pause(ids[2])
        assertEquals(PAUSED, store.statusOf(ids[2]))
        executor.finish(ids[0])
        delay(100)
        assertFalse(ids[2] in executor.started)
    }

    @Test fun `resume masuk antrean dan dimulai saat ada slot`() = runBlocking {
        config.apply(EngineSettings(maxConcurrentTasks = 1))
        val ids = List(2) { store.add() }
        manager.kick()
        waitUntil { ids[0] in executor.started }
        manager.pause(ids[0])
        waitUntil { ids[1] in executor.started } // ids[1] mengisi slot
        manager.resume(ids[0])
        assertEquals(QUEUED, store.statusOf(ids[0]))
        executor.finish(ids[1])
        waitUntil("task pertama mulai lagi") { executor.started.count { it == ids[0] } == 2 }
    }

    @Test fun `resume pada task yang sedang berjalan diabaikan`() = runBlocking {
        val id = store.add()
        manager.kick()
        waitUntil { id in executor.started }
        manager.resume(id)
        assertEquals(RUNNING, store.statusOf(id))
        assertEquals(1, executor.started.size)
    }

    @Test fun `retry menjalankan ulang task gagal`() = runBlocking {
        val id = store.add()
        manager.kick()
        waitUntil { id in executor.started }
        executor.finish(id, "fail")
        waitUntil("gagal") { store.statusOf(id) == FAILED }
        manager.retry(id)
        waitUntil("jalan lagi") { executor.started.count { it == id } == 2 }
        assertEquals(RUNNING, store.statusOf(id))
    }

    @Test fun `task gagal tidak menahan slot`() = runBlocking {
        config.apply(EngineSettings(maxConcurrentTasks = 1))
        val ids = List(2) { store.add() }
        manager.kick()
        waitUntil { ids[0] in executor.started }
        executor.finish(ids[0], "fail")
        waitUntil("task kedua mulai") { ids[1] in executor.started }
    }

    @Test fun `kesalahan tak terduga jadi FAILED dan slot lepas`() = runBlocking {
        config.apply(EngineSettings(maxConcurrentTasks = 1))
        val ids = List(2) { store.add() }
        manager.kick()
        waitUntil { ids[0] in executor.started }
        executor.finish(ids[0], "boom")
        waitUntil("FAILED") { store.statusOf(ids[0]) == FAILED }
        assertTrue(store.errorOf(ids[0])!!.contains("meledak"))
        waitUntil("task kedua mulai") { ids[1] in executor.started }
    }

    @Test fun `cancel menghapus task dan membersihkan file sementara`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.cancel(ids[0])
        assertNull(store.get(ids[0]))
        assertEquals(listOf(ids[0]), files.deletedTemp.toList())
        assertTrue(files.deletedFinal.isEmpty())
        waitUntil("task ketiga mulai") { ids[2] in executor.started }
    }

    @Test fun `cancel menghapus file hasil bila ada`() = runBlocking {
        val id = store.add(status = PAUSED, finalUri = File(dir, "x.mp4").path)
        manager.cancel(id)
        assertEquals(listOf(id), files.deletedFinal.toList())
        assertNull(store.get(id))
    }

    @Test fun `cancel task selesai tidak berbuat apa-apa`() = runBlocking {
        val id = store.add(status = COMPLETED, finalUri = "/x.mp4")
        manager.cancel(id)
        assertNotNull(store.get(id))
        assertTrue(files.deletedTemp.isEmpty() && files.deletedFinal.isEmpty())
    }

    @Test fun `cancel semua untuk satu anime`() = runBlocking {
        val a1 = store.add(seriesId = "A", status = PAUSED)
        val a2 = store.add(seriesId = "A", status = PAUSED)
        val b1 = store.add(seriesId = "B", status = PAUSED)
        manager.cancelAllForSeries("A")
        assertNull(store.get(a1)); assertNull(store.get(a2))
        assertNotNull(store.get(b1))
    }

    @Test fun `pauseAll lalu resumeAll`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.pauseAll()
        assertEquals(listOf(PAUSED, PAUSED, PAUSED), ids.map { store.statusOf(it) })
        manager.resumeAll()
        waitUntil("dua jalan lagi") { ids.count { store.statusOf(it) == RUNNING } == 2 }
        assertEquals(1, ids.count { store.statusOf(it) == QUEUED })
    }

    @Test fun `cancelAll mengosongkan antrean`() = runBlocking {
        List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.cancelAll()
        assertTrue(store.ids().isEmpty())
    }

    @Test fun `moveUp mengubah giliran berikutnya`() = runBlocking {
        config.apply(EngineSettings(maxConcurrentTasks = 1))
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { ids[0] in executor.started }
        manager.moveUp(ids[2])
        executor.finish(ids[0])
        waitUntil("task ketiga lebih dulu") { executor.started.size == 2 }
        assertEquals(ids[2], executor.started[1])
    }

    @Test fun `menaikkan batas langsung memulai tambahan`() = runBlocking {
        config.apply(EngineSettings(maxConcurrentTasks = 1))
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 1 }
        manager.applySettings(EngineSettings(maxConcurrentTasks = 3))
        waitUntil("semua jalan") { executor.started.size == 3 }
        assertEquals(listOf(RUNNING, RUNNING, RUNNING), ids.map { store.statusOf(it) })
    }

    @Test fun `menurunkan batas tidak menghentikan yang berjalan`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil { executor.started.size == 2 }
        manager.applySettings(EngineSettings(maxConcurrentTasks = 1))
        delay(50)
        assertEquals(listOf(RUNNING, RUNNING, QUEUED), ids.map { store.statusOf(it) })
        executor.finish(ids[0])
        delay(100)
        assertEquals(QUEUED, store.statusOf(ids[2])) // masih ada satu berjalan = batas
    }

    @Test fun `start memulihkan task yang terputus`() = runBlocking {
        val ids = List(3) { store.add(status = RUNNING) }
        manager.start()
        waitUntil("dua mulai") { executor.started.size == 2 }
        assertEquals(setOf(ids[0], ids[1]), executor.started.toSet())
        assertEquals(QUEUED, store.statusOf(ids[2]))
    }

    @Test fun `kick serentak tidak menjalankan task dua kali`() = runBlocking {
        val ids = List(2) { store.add() }
        (1..20).map { async(Dispatchers.Default) { manager.kick() } }.awaitAll()
        waitUntil { executor.started.size >= 2 }
        delay(100)
        assertEquals(ids.sorted(), executor.started.sorted())
    }

    @Test fun `batas host dipulihkan saat task mulai`() = runBlocking {
        config.hostLimiter.setLimit("a.com", 1)
        store.add()
        manager.kick()
        waitUntil { executor.started.size == 1 }
        assertEquals(8, config.hostLimiter.limitFor("a.com"))
    }

    @Test fun `pause lalu resume cepat tidak membuat task macet`() = runBlocking {
        val id = store.add()
        manager.kick()
        waitUntil { id in executor.started }
        repeat(5) {
            manager.pause(id)
            manager.resume(id)
        }
        waitUntil("berjalan lagi") { store.statusOf(id) == RUNNING && executor.started.size >= 2 }
        waitUntil("job aktif") { statuses()[id] == RUNNING }
        executor.finish(id)
        waitUntil("selesai") { store.statusOf(id) == COMPLETED }
    }
}
