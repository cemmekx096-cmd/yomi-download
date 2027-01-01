// app/src/test/java/id/yomi/app/download/http/HttpRangeDownloaderTest.kt
package id.yomi.app.download.http

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryConfig
import id.yomi.app.download.retry.RetryPolicy
import id.yomi.app.download.testutil.FakeHttpTransport
import id.yomi.app.download.testutil.FakeResponse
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Membungkus transport: [intercept] menerima permintaan dan nomor urutnya (mulai 1); null berarti lanjutkan normal. */
private class FlakyTransport(
    val inner: FakeHttpTransport,
    val intercept: (HttpRequestSpec, Int) -> HttpResponse?,
) : HttpTransport {
    private val counter = AtomicInteger()
    override suspend fun execute(spec: HttpRequestSpec): HttpResponse {
        val n = counter.incrementAndGet()
        return intercept(spec, n) ?: inner.execute(spec)
    }
}

private fun status(code: Int, headers: Map<String, String> = emptyMap()) = FakeResponse(code, headers, ByteArray(0), null)
private fun HttpRequestSpec.isProbe() = rangeStart == 0L && rangeEndInclusive == 0L

private class Recorder : RangeDownloadListener {
    val plans = CopyOnWriteArrayList<DownloadPlan>()
    val totals = CopyOnWriteArrayList<Long>()
    @Volatile var lastByChunk: Map<Int, Long> = emptyMap()
    val retries = CopyOnWriteArrayList<Pair<ErrorKind, Long>>()
    override fun onPlan(plan: DownloadPlan) { plans += plan }
    override fun onProgress(totalDone: Long, doneByChunk: Map<Int, Long>) { totals += totalDone; lastByChunk = doneByChunk }
    override fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) { retries += error.kind to delayMs }
}

class HttpRangeDownloaderTest {

    private lateinit var dir: File
    private lateinit var target: File
    private val data = testBytes(10_000)
    private val sleeps = CopyOnWriteArrayList<Long>()
    private val url = "https://a.com/v.mp4"

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("dl").toFile()
        target = File(dir, "out.part")
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun downloader(
        t: HttpTransport,
        hosts: HostLimiter = HostLimiter(8),
        config: RetryConfig = RetryConfig(),
    ) = HttpRangeDownloader(
        transport = t,
        limiter = RateLimiter(0L),
        hostLimiter = hosts,
        policy = RetryPolicy(config) { 0.5 },
        sleeper = { sleeps += it },
        bufferSize = 512,
        progressIntervalMs = 0L,
    )

    private fun params(link: LinkHolder = LinkHolder(LinkInfo(url)), connections: Int = 4, resume: ResumeState? = null) =
        RangeDownloadParams(link, target, maxConnections = connections, minChunkBytes = 1000, resume = resume)

    @Test fun `unduhan baru dengan empat koneksi`() = runBlocking {
        val t = FakeHttpTransport(data)
        val rec = Recorder()
        val result = downloader(t).download(params(), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(4, rec.plans.single().chunks.size)
        assertTrue(rec.plans.single().supportsRange)
        assertEquals(10_000L, rec.totals.last())
        assertEquals(10_000L, rec.lastByChunk.values.sum())
        assertEquals(5, t.requests.size) // 1 probe + 4 potongan
    }

    @Test fun `progres tidak pernah turun`() = runBlocking {
        val rec = Recorder()
        downloader(FakeHttpTransport(data)).download(params(), rec)
        rec.totals.zipWithNext().forEach { (a, b) -> assertTrue("$a > $b", b >= a) }
    }

    @Test fun `koneksi putus lalu lanjut dari titik putus`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { spec, n -> if (n == 2) { t.cutAfterBytes = 700 }; null }
        val rec = Recorder()
        val result = downloader(flaky).download(params(connections = 1), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(listOf(1000L), sleeps.toList())
        val resumed = t.requests.last()
        assertEquals(700L, resumed.rangeStart)
        assertEquals(listOf(ErrorKind.NETWORK), rec.retries.map { it.first })
    }

    @Test fun `percobaan tidak habis bila tiap kali ada kemajuan`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { _, n -> if (n in 2..9) { t.cutAfterBytes = 500 }; null } // 8 putus berturut-turut
        val result = downloader(flaky).download(params(connections = 1), Recorder())
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
    }

    @Test fun `gagal terus tanpa kemajuan berakhir Failed`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { spec, _ -> if (!spec.isProbe()) status(500) else null }
        val result = downloader(flaky).download(params(connections = 1), Recorder())
        assertTrue(result is RangeResult.Failed)
        assertEquals(ErrorKind.SERVER_ERROR, (result as RangeResult.Failed).error.kind)
        assertEquals(listOf(1000L, 2000L, 4000L, 8000L, 16000L), sleeps.toList())
    }

    @Test fun `429 menghormati retry after dan menurunkan batas host`() = runBlocking {
        val t = FakeHttpTransport(data)
        val hosts = HostLimiter(8)
        val flaky = FlakyTransport(t) { spec, n -> if (n == 2) status(429, mapOf("retry-after" to "30")) else null }
        val result = downloader(flaky, hosts).download(params(connections = 1), Recorder())
        assertEquals(RangeResult.Completed(10_000), result)
        assertEquals(30_000L, sleeps.single())
        assertEquals(7, hosts.limitFor("a.com"))
    }

    @Test fun `403 meminta link baru sekali untuk semua koneksi`() = runBlocking {
        val t = FakeHttpTransport(data)
        val refreshed = AtomicInteger()
        val link = LinkHolder(LinkInfo("https://old.com/v.mp4")) { refreshed.incrementAndGet(); LinkInfo("https://new.com/v.mp4", mapOf("T" to "2")) }
        val flaky = FlakyTransport(t) { spec, _ -> if (spec.url.startsWith("https://old.com") && !spec.isProbe()) status(403) else null }
        val result = downloader(flaky).download(params(link, connections = 4), Recorder())
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(1, refreshed.get())
        assertTrue(t.requests.filter { !it.isProbe() }.all { it.url.startsWith("https://new.com") && it.headers["T"] == "2" })
    }

    @Test fun `403 tanpa pemuat ulang gagal dengan pesan jelas`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { spec, _ -> if (!spec.isProbe()) status(403) else null }
        val result = downloader(flaky).download(params(connections = 1), Recorder())
        assertEquals(ErrorKind.LINK_EXPIRED, (result as RangeResult.Failed).error.kind)
        assertTrue(result.message.contains("link baru"))
    }

    @Test fun `link terus ditolak berhenti setelah batas pembaruan`() = runBlocking {
        val t = FakeHttpTransport(data)
        val refreshed = AtomicInteger()
        val link = LinkHolder(LinkInfo(url)) { refreshed.incrementAndGet(); LinkInfo(url) }
        val flaky = FlakyTransport(t) { spec, _ -> if (!spec.isProbe()) status(403) else null }
        val result = downloader(flaky).download(params(link, connections = 1), Recorder())
        assertTrue(result is RangeResult.Failed)
        assertEquals(2, refreshed.get())
    }

    @Test fun `file berubah di tengah mulai dari nol`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { _, n -> if (n == 2) { t.etag = "\"v2\"" }; null }
        val rec = Recorder()
        val result = downloader(flaky).download(params(connections = 2), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(2, rec.plans.size)
        assertEquals("\"v1\"", rec.plans[0].validator)
        assertEquals("\"v2\"", rec.plans[1].validator)
    }

    @Test fun `server tanpa range memakai satu koneksi`() = runBlocking {
        val t = FakeHttpTransport(data, supportsRange = false)
        val rec = Recorder()
        val result = downloader(t).download(params(), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(false, rec.plans.single().supportsRange)
        assertEquals(1, rec.plans.single().chunks.size)
    }

    @Test fun `range ternyata tidak didukung pindah ke satu koneksi`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { _, n -> if (n == 2) { t.supportsRange = false }; null }
        val rec = Recorder()
        val result = downloader(flaky).download(params(connections = 3), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(listOf(true, false), rec.plans.map { it.supportsRange })
    }

    @Test fun `unduhan utuh yang putus diulang dari awal`() = runBlocking {
        val t = FakeHttpTransport(data, supportsRange = false)
        val flaky = FlakyTransport(t) { _, n -> if (n == 2) { t.cutAfterBytes = 3000 }; null }
        val result = downloader(flaky).download(params(), Recorder())
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
    }

    @Test fun `resume hanya mengunduh yang tersisa`() = runBlocking {
        val t = FakeHttpTransport(data)
        // dua potongan: 0-4999 sudah penuh, 5000-9999 baru 2000 byte
        val chunks = listOf(ChunkRange(0, 0, 4999), ChunkRange(1, 5000, 9999))
        target.writeBytes(ByteArray(10_000))
        RangeSink(target, 10_000).use { it.write(0, data, 0, 5000); it.write(5000, data, 5000, 2000) }
        val resume = ResumeState(10_000, "\"v1\"", chunks, mapOf(0 to 5000L, 1 to 2000L))
        val rec = Recorder()
        val result = downloader(t).download(params(resume = resume), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        val chunkRequests = t.requests.filter { !it.isProbe() }
        assertEquals(1, chunkRequests.size)
        assertEquals(7000L, chunkRequests.single().rangeStart)
        assertEquals(chunks, rec.plans.single().chunks)
        assertEquals("\"v1\"", chunkRequests.single().ifRange)
    }

    @Test fun `resume dibuang bila validator berbeda`() = runBlocking {
        val t = FakeHttpTransport(data, etag = "\"v9\"")
        val chunks = listOf(ChunkRange(0, 0, 9999))
        target.writeBytes(ByteArray(10_000))
        val resume = ResumeState(10_000, "\"v1\"", chunks, mapOf(0 to 9000L))
        val rec = Recorder()
        val result = downloader(t).download(params(resume = resume, connections = 2), rec)
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(2, rec.plans.single().chunks.size) // rencana baru, bukan yang lama
    }

    @Test fun `resume dibuang bila file sementara hilang`() = runBlocking {
        val t = FakeHttpTransport(data)
        val resume = ResumeState(10_000, "\"v1\"", listOf(ChunkRange(0, 0, 9999)), mapOf(0 to 9000L))
        val result = downloader(t).download(params(resume = resume, connections = 1), Recorder())
        assertEquals(RangeResult.Completed(10_000), result)
        assertArrayEquals(data, target.readBytes())
        assertEquals(0L, t.requests.last().rangeStart)
    }

    @Test fun `ruang habis menjeda bukan gagal`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { spec, _ -> if (!spec.isProbe()) throw IOException("write failed: ENOSPC (No space left on device)") else null }
        val result = downloader(flaky).download(params(connections = 1), Recorder())
        assertTrue(result is RangeResult.Paused)
    }

    @Test fun `404 pada probe tanpa pemuat ulang gagal`() = runBlocking {
        val t = FakeHttpTransport(data)
        t.script(404)
        val result = downloader(t).download(params(), Recorder())
        assertEquals(ErrorKind.NOT_FOUND, (result as RangeResult.Failed).error.kind)
    }

    @Test fun `dibatalkan saat menunggu retry menyimpan progres terakhir`() = runBlocking {
        val t = FakeHttpTransport(data)
        val flaky = FlakyTransport(t) { _, n -> if (n == 2) { t.cutAfterBytes = 1500 }; null }
        val rec = Recorder()
        val waiting = CompletableDeferred<Unit>()
        val d = HttpRangeDownloader(flaky, RateLimiter(0L), HostLimiter(8), RetryPolicy(RetryConfig()) { 0.5 },
            sleeper = { waiting.complete(Unit); delay(60_000) }, bufferSize = 512, progressIntervalMs = 100_000L)
        val job = launch { d.download(params(connections = 1), rec) }
        waiting.await()
        job.cancelAndJoin()
        assertEquals(1500L, rec.totals.last())
        assertEquals(1500L, rec.lastByChunk[0])
        assertTrue(t.responses.all { it.closed })
    }

    @Test fun `tiga koneksi menulis bersamaan hasilnya utuh`() = runBlocking {
        val big = testBytes(300_000)
        val t = FakeHttpTransport(big)
        val p = RangeDownloadParams(LinkHolder(LinkInfo(url)), target, maxConnections = 3, minChunkBytes = 1000)
        assertEquals(RangeResult.Completed(300_000), downloader(t).download(p, Recorder()))
        assertArrayEquals(big, target.readBytes())
    }

    @Test fun `ruang kurang menjeda sebelum menulis apa pun (multi koneksi)`() = runBlocking {
        val t = FakeHttpTransport(data)
        val asked = CopyOnWriteArrayList<Long>()
        val p = params().copy(spaceCheck = { asked += it; "Ruang kurang" })
        val result = downloader(t).download(p, Recorder())
        assertEquals(RangeResult.Paused("Ruang kurang"), result)
        assertEquals(listOf(10_000L), asked.toList())
        assertEquals(1, t.requests.size) // hanya probe
        assertTrue(!target.exists() || target.length() == 0L)
    }

    @Test fun `ruang kurang menjeda unduhan tanpa dukungan range`() = runBlocking {
        val t = FakeHttpTransport(data, supportsRange = false)
        val asked = CopyOnWriteArrayList<Long>()
        val p = params(connections = 1).copy(spaceCheck = { asked += it; "Ruang kurang" })
        val result = downloader(t).download(p, Recorder())
        assertEquals(RangeResult.Paused("Ruang kurang"), result)
        assertEquals(listOf(10_000L), asked.toList())
        assertEquals(1, t.requests.size)
    }

    @Test fun `ruang cukup tidak mengubah hasil`() = runBlocking {
        val p = params().copy(spaceCheck = { null })
        assertEquals(RangeResult.Completed(10_000), downloader(FakeHttpTransport(data)).download(p, Recorder()))
        assertArrayEquals(data, target.readBytes())
    }

    @Test fun `cek ruang pada resume hanya menghitung sisa yang belum diunduh`() = runBlocking {
        val chunks = listOf(ChunkRange(0, 0, 4999), ChunkRange(1, 5000, 9999))
        target.writeBytes(ByteArray(10_000))
        RangeSink(target, 10_000).use { it.write(0, data, 0, 5000); it.write(5000, data, 5000, 2000) }
        val resume = ResumeState(10_000, "\"v1\"", chunks, mapOf(0 to 5000L, 1 to 2000L))
        val asked = CopyOnWriteArrayList<Long>()
        val p = params(resume = resume).copy(spaceCheck = { asked += it; null })
        assertEquals(RangeResult.Completed(10_000), downloader(FakeHttpTransport(data)).download(p, Recorder()))
        assertEquals(listOf(3_000L), asked.toList())
    }
}
