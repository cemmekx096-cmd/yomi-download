// app/src/test/java/id/yomi/app/download/manager/DownloadTaskManagerGateTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus.QUEUED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Pelaksana palsu yang menahan task berjalan sampai dibatalkan. */
private class HoldingExecutor : TaskExecutor {
    val starts = CopyOnWriteArrayList<Long>()
    val cancelled = CopyOnWriteArrayList<Long>()

    override suspend fun run(taskId: Long) {
        starts += taskId
        try {
            CompletableDeferred<Unit>().await()
        } catch (e: CancellationException) {
            cancelled += taskId
            throw e
        }
    }
}

/** Gerbang jaringan ("Hanya Wi-Fi") pada manajer unduhan. */
class DownloadTaskManagerGateTest {

    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var executor: HoldingExecutor
    private lateinit var scope: CoroutineScope
    private lateinit var manager: DownloadTaskManager

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("gate").toFile()
        store = InMemoryTaskStore()
        executor = HoldingExecutor()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        manager = DownloadTaskManager(store, executor, EngineConfig(initial = EngineSettings(maxConcurrentTasks = 2)), FakeTaskFiles(dir), scope)
    }

    @After fun tearDown() {
        scope.cancel()
        dir.deleteRecursively()
    }

    private fun waitUntil(message: String, timeoutMs: Long = 3000, condition: () -> Boolean) = runBlocking {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Waktu habis menunggu: $message")
            delay(5)
        }
    }

    @Test fun `gerbang terbuka secara bawaan`() {
        assertFalse(manager.networkBlocked.value)
    }

    @Test fun `gerbang tertutup sejak awal tidak memulai apa pun`() = runBlocking {
        val ids = List(2) { store.add() }
        manager.presetNetworkAllowed(false)
        assertTrue(manager.networkBlocked.value)
        manager.kick()
        delay(80)
        assertTrue(executor.starts.isEmpty())
        assertEquals(listOf(QUEUED, QUEUED), ids.map { store.statusOf(it) })
    }

    @Test fun `membuka gerbang memulai antrean`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.presetNetworkAllowed(false)
        manager.kick()
        manager.setNetworkAllowed(true)
        waitUntil("dua mulai") { executor.starts.size == 2 }
        assertFalse(manager.networkBlocked.value)
        assertEquals(2, ids.count { store.statusOf(it) == RUNNING })
    }

    @Test fun `menutup gerbang menghentikan yang berjalan dan mengembalikannya ke antrean`() = runBlocking {
        val ids = List(3) { store.add() }
        manager.kick()
        waitUntil("dua mulai") { executor.starts.size == 2 }
        manager.setNetworkAllowed(false)
        assertEquals(2, executor.cancelled.size)
        assertEquals(listOf(QUEUED, QUEUED, QUEUED), ids.map { store.statusOf(it) })
        delay(80)
        assertEquals(2, executor.starts.size) // tidak ada yang baru dimulai selama tertutup
        assertTrue(manager.networkBlocked.value)
    }

    @Test fun `gerbang dibuka lagi melanjutkan task yang tadi dihentikan`() = runBlocking {
        val ids = List(2) { store.add() }
        manager.kick()
        waitUntil("dua mulai") { executor.starts.size == 2 }
        manager.setNetworkAllowed(false)
        manager.setNetworkAllowed(true)
        waitUntil("mulai lagi") { executor.starts.size == 4 }
        assertEquals(listOf(RUNNING, RUNNING), ids.map { store.statusOf(it) })
    }

    @Test fun `task baru saat gerbang tertutup tetap menunggu`() = runBlocking {
        manager.presetNetworkAllowed(false)
        val id = store.add()
        manager.kick()
        delay(80)
        assertEquals(QUEUED, store.statusOf(id))
        assertTrue(executor.starts.isEmpty())
    }
}
