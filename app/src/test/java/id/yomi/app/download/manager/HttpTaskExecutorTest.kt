// app/src/test/java/id/yomi/app/download/manager/HttpTaskExecutorTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.FAILED
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.QUEUED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.testutil.FakeHttpTransport
import id.yomi.app.download.testutil.FakeResponse
import id.yomi.app.download.testutil.FakeTaskFiles
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.testutil.testBytes
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class UrlRoutingTransport(
    val inner: FakeHttpTransport,
    val rule: (HttpRequestSpec) -> HttpResponse?,
) : HttpTransport {
    override suspend fun execute(spec: HttpRequestSpec): HttpResponse = rule(spec) ?: inner.execute(spec)
}

class HttpTaskExecutorTest {

    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private lateinit var files: FakeTaskFiles
    private lateinit var live: LiveProgress
    private lateinit var config: EngineConfig
    private val data = testBytes(3_500_000)
    private val sleeps = CopyOnWriteArrayList<Long>()

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("exec").toFile()
        store = InMemoryTaskStore()
        files = FakeTaskFiles(dir)
        live = LiveProgress()
        config = EngineConfig(initial = EngineSettings(connectionsPerFile = 4))
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun executor(
        transport: HttpTransport,
        taskFiles: id.yomi.app.download.manager.TaskFiles = files,
        linkSource: LinkSource = LinkSource { null },
        onCompleted: suspend (DownloadTaskEntity, File) -> Unit = { _, _ -> },
        sleeper: suspend (Long) -> Unit = { sleeps += it },
    ) = HttpTaskExecutor(store, taskFiles, transport, config, live, linkSource, onCompleted,
        sleeper = sleeper, flushIntervalMs = 20L)

    private fun waitUntil(message: String, timeoutMs: Long = 3000, condition: () -> Boolean) = runBlocking {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Waktu habis menunggu: $message")
            delay(5)
        }
    }

    @Test fun `unduhan selesai dipindah dan dicatat`() = runBlocking {
        val id = store.add(status = RUNNING)
        var completedFile: File? = null
        executor(FakeHttpTransport(data), onCompleted = { _, f -> completedFile = f }).run(id)

        assertEquals(COMPLETED, store.statusOf(id))
        val task = store.get(id)!!
        val out = File(task.finalUri!!)
        assertArrayEquals(data, out.readBytes())
        assertEquals(out, completedFile)
        assertEquals(listOf(id), files.deletedTemp.toList())
        assertFalse(File(dir, "tmp/$id/media.part").exists())
        // rencana dan progres tersimpan
        assertEquals(4, store.plans[id]!!.chunks.size)
        assertTrue(task.supportsResume)
        assertEquals(data.size.toLong(), store.progress[id]!!.second)
        assertEquals(0L, live.speedBytesPerSec(id)) // data hidup dibersihkan
    }

    @Test fun `404 menjadi gagal dengan pesan`() = runBlocking {
        val id = store.add(status = RUNNING)
        val t = FakeHttpTransport(data)
        t.script(404)
        executor(t).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.isNotBlank())
        assertNull(store.get(id)!!.finalUri)
    }

    @Test fun `ruang habis menjeda`() = runBlocking {
        val id = store.add(status = RUNNING)
        val t = UrlRoutingTransport(FakeHttpTransport(data)) { spec ->
            if (spec.rangeStart != 0L || spec.rangeEndInclusive != 0L) throw IOException("write failed: ENOSPC (No space left on device)") else null
        }
        executor(t).run(id)
        assertEquals(PAUSED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("Ruang"))
    }

    @Test fun `task HLS dengan isi bukan playlist gagal dengan pesan jelas`() = runBlocking {
        val id = store.add(status = RUNNING, type = DownloadType.HLS_MEDIA)
        executor(FakeHttpTransport(data)).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("playlist"))
        assertNull(store.get(id)!!.finalUri)
    }

    @Test fun `task yang tidak berjalan dilewati`() = runBlocking {
        val id = store.add(status = QUEUED)
        val t = FakeHttpTransport(data)
        executor(t).run(id)
        assertEquals(QUEUED, store.statusOf(id))
        assertTrue(t.requests.isEmpty())
    }

    @Test fun `task yang tidak ada dilewati`() = runBlocking {
        executor(FakeHttpTransport(data)).run(999)
    }

    @Test fun `dibatalkan menyimpan progres tanpa mengubah status lalu bisa dilanjutkan`() = runBlocking {
        val id = store.add(status = RUNNING)
        config.apply(EngineSettings(connectionsPerFile = 1))
        val inner = FakeHttpTransport(data)
        val counter = AtomicInteger()
        // permintaan 1 adalah probe; yang kedua (potongan pertama) diputus setelah 1,5 MB
        val t = UrlRoutingTransport(inner) { if (counter.incrementAndGet() == 2) inner.cutAfterBytes = 1_500_000; null }
        val waiting = CompletableDeferred<Unit>()
        val job = launch { executor(t, sleeper = { waiting.complete(Unit); delay(60_000) }).run(id) }
        waiting.await()
        // ticker sudah menyimpan rencana sebelum dibatalkan
        waitUntil("rencana tersimpan") { store.plans[id] != null }
        job.cancelAndJoin()

        assertEquals(RUNNING, store.statusOf(id)) // manager yang menentukan status
        assertEquals(1_500_000L, store.progress[id]!!.second)
        assertTrue(File(dir, "tmp/$id/media.part").exists()) // file sementara dipertahankan
        assertTrue(files.deletedTemp.isEmpty())

        // lanjut: server sehat, hanya sisanya yang diminta
        val t2 = FakeHttpTransport(data)
        executor(t2).run(id)
        assertEquals(COMPLETED, store.statusOf(id))
        assertArrayEquals(data, File(store.get(id)!!.finalUri!!).readBytes())
        val chunkRequest = t2.requests.single { it.rangeEndInclusive != 0L }
        assertEquals(1_500_000L, chunkRequest.rangeStart)
        assertEquals("\"v1\"", chunkRequest.ifRange)
    }

    @Test fun `link ditolak meminta link baru dari sumber`() = runBlocking {
        val id = store.add(status = RUNNING, mediaUrl = "https://old.com/v.mp4")
        val refreshed = AtomicInteger()
        val t = UrlRoutingTransport(FakeHttpTransport(data)) { spec ->
            if (spec.url.startsWith("https://old.com") && spec.rangeEndInclusive != 0L) FakeResponse(403, emptyMap(), ByteArray(0), null) else null
        }
        executor(t, linkSource = { refreshed.incrementAndGet(); LinkInfo("https://new.com/v.mp4") }).run(id)
        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(1, refreshed.get())
    }

    @Test fun `onCompleted yang gagal tidak membatalkan hasil`() = runBlocking {
        val id = store.add(status = RUNNING)
        executor(FakeHttpTransport(data), onCompleted = { _, _ -> throw IllegalStateException("meta gagal") }).run(id)
        assertEquals(COMPLETED, store.statusOf(id))
    }

    @Test fun `gagal memindahkan file menjadi FAILED`() = runBlocking {
        val id = store.add(status = RUNNING)
        val broken = object : id.yomi.app.download.manager.TaskFiles by files {
            override fun finalize(task: DownloadTaskEntity, source: File): File = throw IOException("disk penuh")
        }
        executor(FakeHttpTransport(data), taskFiles = broken).run(id)
        assertEquals(FAILED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.contains("disk penuh"))
    }

    @Test fun `HTTP_SINGLE memakai satu koneksi`() = runBlocking {
        val id = store.add(status = RUNNING, type = DownloadType.HTTP_SINGLE)
        executor(FakeHttpTransport(data)).run(id)
        assertEquals(COMPLETED, store.statusOf(id))
        assertEquals(1, store.plans[id]!!.chunks.size)
    }

    @Test fun `jumlah koneksi mengikuti pengaturan`() = runBlocking {
        val id = store.add(status = RUNNING)
        config.apply(EngineSettings(connectionsPerFile = 2))
        executor(FakeHttpTransport(data)).run(id)
        assertEquals(2, store.plans[id]!!.chunks.size)
    }

    @Test fun `kegagalan menyimpan progres tidak menghentikan unduhan`() = runBlocking {
        val id = store.add(status = RUNNING)
        val failing = object : TaskStore by store {
            override suspend fun saveProgress(id: Long, doneByChunk: Map<Int, Long>, totalDone: Long) = throw IllegalStateException("db rusak")
        }
        val exec = HttpTaskExecutor(failing, files, FakeHttpTransport(data), config, live, sleeper = { }, flushIntervalMs = 20L)
        exec.run(id)
        assertEquals(COMPLETED, store.statusOf(id))
    }

    @Test fun `ruang kosong kurang menjeda task dengan pesan dan tanpa mengunduh`() = runBlocking {
        val id = store.add(status = RUNNING)
        files.free = 1_000_000L
        val t = FakeHttpTransport(data)
        executor(t).run(id)
        assertEquals(PAUSED, store.statusOf(id))
        assertTrue(store.errorOf(id)!!.startsWith("Ruang penyimpanan kurang"))
        assertEquals(1, t.requests.size) // hanya probe
        assertNull(store.get(id)!!.finalUri)
    }

    @Test fun `ruang kosong cukup mengunduh seperti biasa`() = runBlocking {
        val id = store.add(status = RUNNING)
        files.free = data.size.toLong() + 100_000_000L
        executor(FakeHttpTransport(data)).run(id)
        assertEquals(COMPLETED, store.statusOf(id))
    }
}
