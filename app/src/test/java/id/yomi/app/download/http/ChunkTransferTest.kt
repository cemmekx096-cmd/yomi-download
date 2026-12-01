// app/src/test/java/id/yomi/app/download/http/ChunkTransferTest.kt
package id.yomi.app.download.http

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.testutil.FakeHttpTransport
import id.yomi.app.download.testutil.testBytes
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ChunkTransferTest {

    private lateinit var dir: File
    private val data = testBytes(10_000)

    @Before fun setUp() { dir = java.nio.file.Files.createTempDirectory("chunk").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun fakeLimiter(waits: MutableList<Long> = mutableListOf()) = RateLimiter(0L) { waits += it }

    private suspend fun run(
        t: FakeHttpTransport,
        chunk: ChunkRange,
        done: Long = 0,
        ifRange: String? = null,
        sink: RangeSink,
        counter: AtomicLong = AtomicLong(),
        limiter: RateLimiter = fakeLimiter(),
        buffer: Int = 1024,
    ) = ChunkTransfer(t, limiter, buffer).transfer("https://a.com/v", mapOf("X" to "1"), chunk, done, ifRange, sink) { counter.addAndGet(it.toLong()) }

    private fun failureOf(block: suspend () -> Unit): DownloadFailure = try {
        runBlocking { block() }
        fail("seharusnya gagal"); throw IllegalStateException()
    } catch (e: DownloadFailure) { e }

    @Test fun `potongan tengah ditulis di posisi yang benar`() = runBlocking {
        val f = File(dir, "o.bin")
        val counter = AtomicLong()
        RangeSink(f, data.size.toLong()).use { sink ->
            run(FakeHttpTransport(data), ChunkRange(1, 3000, 5999), sink = sink, counter = counter)
        }
        val out = f.readBytes()
        assertArrayEquals(data.copyOfRange(3000, 6000), out.copyOfRange(3000, 6000))
        assertEquals(3000L, counter.get())
    }

    @Test fun `lanjut dari byte yang sudah tertulis`() = runBlocking {
        val f = File(dir, "o.bin")
        val t = FakeHttpTransport(data)
        RangeSink(f, data.size.toLong()).use { sink ->
            sink.write(0, data, 0, 1500)
            run(t, ChunkRange(0, 0, 3999), done = 1500, ifRange = "\"v1\"", sink = sink)
        }
        assertArrayEquals(data.copyOfRange(0, 4000), f.readBytes().copyOfRange(0, 4000))
        val req = t.requests.single()
        assertEquals(1500L, req.rangeStart)
        assertEquals("\"v1\"", req.effectiveHeaders()["If-Range"])
    }

    @Test fun `potongan yang sudah selesai tidak meminta apa pun`() = runBlocking {
        val t = FakeHttpTransport(data)
        RangeSink(File(dir, "o.bin"), 100).use { sink ->
            run(t, ChunkRange(0, 0, 99), done = 100, sink = sink)
        }
        assertTrue(t.requests.isEmpty())
    }

    @Test fun `tidak membaca melebihi potongan`() = runBlocking {
        val f = File(dir, "o.bin")
        val counter = AtomicLong()
        RangeSink(f, data.size.toLong()).use { sink ->
            run(FakeHttpTransport(data), ChunkRange(0, 0, 99), sink = sink, counter = counter, buffer = 64)
        }
        assertEquals(100L, counter.get())
    }

    @Test fun `server mengabaikan range tanpa if range`() {
        val t = FakeHttpTransport(data, supportsRange = false)
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), sink = it) } }
        assertEquals(ErrorKind.RANGE_NOT_SUPPORTED, e.error.kind)
        assertTrue(t.responses.single().closed)
    }

    @Test fun `file berubah terdeteksi lewat if range`() {
        val t = FakeHttpTransport(data, etag = "\"v2\"")
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), ifRange = "\"v1\"", sink = it) } }
        assertEquals(ErrorKind.VALIDATOR_CHANGED, e.error.kind)
    }

    @Test fun `416 jadi validator berubah`() {
        val t = FakeHttpTransport(data)
        t.script(416)
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), sink = it) } }
        assertEquals(ErrorKind.VALIDATOR_CHANGED, e.error.kind)
    }

    @Test fun `403 jadi link kedaluwarsa`() {
        val t = FakeHttpTransport(data)
        t.script(403)
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), sink = it) } }
        assertEquals(ErrorKind.LINK_EXPIRED, e.error.kind)
    }

    @Test fun `429 membawa retry after`() {
        val t = FakeHttpTransport(data)
        t.script(429, mapOf("retry-after" to "12"))
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), sink = it) } }
        assertEquals(ErrorKind.RATE_LIMITED, e.error.kind)
        assertEquals(12_000L, e.error.retryAfterMs)
    }

    @Test fun `content range salah ditolak`() {
        val t = FakeHttpTransport(data)
        t.script(206, mapOf("content-range" to "bytes 500-999/10000"))
        val e = failureOf { RangeSink(File(dir, "o.bin"), 100).use { run(t, ChunkRange(0, 0, 99), sink = it) } }
        assertEquals(ErrorKind.RANGE_NOT_SUPPORTED, e.error.kind)
    }

    @Test fun `koneksi putus mencatat byte yang sudah tertulis`() = runBlocking {
        val f = File(dir, "o.bin")
        val t = FakeHttpTransport(data)
        t.cutAfterBytes = 2500
        val counter = AtomicLong()
        RangeSink(f, data.size.toLong()).use { sink ->
            try {
                run(t, ChunkRange(0, 0, 9999), sink = sink, counter = counter)
                fail("seharusnya putus")
            } catch (_: IOException) { }
            // yang tertulis memang yang tercatat, dan isinya benar
            assertEquals(2500L, counter.get())
            assertArrayEquals(data.copyOfRange(0, 2500), f.readBytes().copyOfRange(0, 2500))
            // lanjut dari titik putus
            run(t, ChunkRange(0, 0, 9999), done = counter.get(), sink = sink, counter = counter)
        }
        assertEquals(10_000L, counter.get())
        assertArrayEquals(data, f.readBytes())
    }

    @Test fun `pembatas kecepatan dipanggil untuk tiap potongan baca`() = runBlocking {
        val waits = mutableListOf<Long>()
        val limiter = RateLimiter(1000L, { 1_000_000_000L }) { waits += it }
        val f = File(dir, "o.bin")
        RangeSink(f, 3000).use { sink ->
            run(FakeHttpTransport(data), ChunkRange(0, 0, 2999), sink = sink, limiter = limiter, buffer = 1000)
        }
        // burst awal 1000 gratis; dua potongan lagi harus menunggu
        assertEquals(2, waits.size)
        assertArrayEquals(data.copyOfRange(0, 3000), f.readBytes())
    }

    @Test fun `pembatalan menutup balasan`() = runBlocking {
        val t = FakeHttpTransport(data)
        val started = CompletableDeferred<Unit>()
        val slow = RateLimiter(1L, { 1_000_000_000L }) { started.complete(Unit); delay(60_000) }
        RangeSink(File(dir, "o.bin"), data.size.toLong()).use { sink ->
            val job = launch { run(t, ChunkRange(0, 0, 9999), sink = sink, limiter = slow, buffer = 100) }
            // burst 1 byte gratis lalu menunggu lama
            started.await()
            job.cancelAndJoin()
        }
        assertTrue(t.responses.single().closed)
    }

    @Test fun `byte yang dihitung sama dengan isi file pada potongan berurutan`() = runBlocking {
        val f = File(dir, "o.bin")
        val t = FakeHttpTransport(data)
        RangeSink(f, data.size.toLong()).use { sink ->
            val chunks = listOf(ChunkRange(0, 0, 3332), ChunkRange(1, 3333, 6665), ChunkRange(2, 6666, 9999))
            chunks.map { c -> async { run(t, c, sink = sink, buffer = 777) } }.forEach { it.await() }
        }
        assertArrayEquals(data, f.readBytes())
    }
}
