// app/src/test/java/id/yomi/app/download/hls/HlsSegmentDownloaderTest.kt
package id.yomi.app.download.hls

import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.RetryPolicy
import id.yomi.app.download.testutil.FakeResponse
import id.yomi.app.download.testutil.RoutedHttpTransport
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HlsSegmentDownloaderTest {

    private lateinit var root: File
    private lateinit var files: SegmentStore
    private val sleeps = CopyOnWriteArrayList<Long>()
    private val headers = mapOf("Referer" to "https://situs.example/")

    @Before fun setUp() {
        root = java.nio.file.Files.createTempDirectory("segdl").toFile()
        files = SegmentStore(File(root, "segments"))
    }

    @After fun tearDown() { root.deleteRecursively() }

    private fun url(i: Int, host: String = "cdn.site") = "https://$host/s/seg$i.ts"

    private fun data(i: Int, size: Int = 40_000 + i * 100) = ByteArray(size) { (it + i * 3).toByte() }

    private fun seg(i: Int, host: String = "cdn.site", range: ByteRange? = null, key: HlsKey? = null) =
        HlsSegment(i, i.toLong(), url(i, host), 4.0, range, key, null, false)

    private fun serveAll(t: RoutedHttpTransport, count: Int, host: String = "cdn.site") {
        for (i in 0 until count) t.serve(url(i, host), data(i))
    }

    private class Recorder : SegmentListener {
        val progress = CopyOnWriteArrayList<IntArray>()
        @Volatile var lastBytes = 0L
        @Volatile var lastEstimate: Long? = null
        val retries = AtomicInteger()
        override fun onProgress(doneSegments: Int, totalSegments: Int, bytesDone: Long, estimatedTotal: Long?) {
            progress += intArrayOf(doneSegments, totalSegments)
            lastBytes = bytesDone
            lastEstimate = estimatedTotal
        }
        override fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) { retries.incrementAndGet() }
    }

    private fun run(
        transport: HttpTransport,
        segments: List<HlsSegment>,
        parallelism: Int = 3,
        store: SegmentStore = files,
        refresher: suspend () -> List<HlsSegment>? = { null },
        postProcess: (ByteArray) -> ByteArray = { it },
        recorder: Recorder = Recorder(),
    ): SegmentResult = runBlocking {
        HlsSegmentDownloader(transport, RateLimiter(0L), HostLimiter(8), RetryPolicy(), sleeper = { sleeps += it })
            .download(SegmentDownloadParams(segments, headers, store, parallelism, refresher, postProcess), recorder)
    }

    private fun assertStored(count: Int) {
        for (i in 0 until count) assertArrayEquals("segmen $i", data(i), files.doneFile(i).readBytes())
    }

    private fun encrypt(plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(plain)
    }

    // ------------------------------------------------------------ dasar

    @Test fun `semua segmen terunduh paralel`() {
        val t = RoutedHttpTransport()
        serveAll(t, 6)
        val result = run(t, (0 until 6).map { seg(it) }, parallelism = 3)
        assertTrue(result is SegmentResult.Completed)
        assertEquals((0 until 6).sumOf { data(it).size }.toLong(), (result as SegmentResult.Completed).totalBytes)
        assertStored(6)
        assertTrue(t.requests.all { it.headers["Referer"] == "https://situs.example/" })
    }

    @Test fun `tanpa segmen gagal`() {
        assertTrue(run(RoutedHttpTransport(), emptyList()) is SegmentResult.Failed)
    }

    @Test fun `paralel lebih besar dari jumlah segmen`() {
        val t = RoutedHttpTransport()
        serveAll(t, 2)
        assertTrue(run(t, (0 until 2).map { seg(it) }, parallelism = 16) is SegmentResult.Completed)
        assertStored(2)
    }

    @Test fun `resume melewati segmen yang sudah selesai`() {
        val t = RoutedHttpTransport()
        serveAll(t, 5)
        files.writeDone(0, data(0))
        files.writeDone(1, data(1))
        val result = run(t, (0 until 5).map { seg(it) })
        assertTrue(result is SegmentResult.Completed)
        assertStored(5)
        assertEquals(setOf(url(2), url(3), url(4)), t.requests.map { it.url }.toSet())
    }

    @Test fun `semua sudah selesai tidak membuat permintaan`() {
        val t = RoutedHttpTransport()
        for (i in 0 until 3) files.writeDone(i, data(i))
        val result = run(t, (0 until 3).map { seg(it) })
        assertTrue(result is SegmentResult.Completed)
        assertTrue(t.requests.isEmpty())
    }

    @Test fun `progres berakhir lengkap dengan perkiraan ukuran`() {
        val t = RoutedHttpTransport()
        serveAll(t, 4)
        val rec = Recorder()
        run(t, (0 until 4).map { seg(it) }, recorder = rec)
        val last = rec.progress.last()
        assertEquals(4, last[0])
        assertEquals(4, last[1])
        val total = (0 until 4).sumOf { data(it).size }.toLong()
        assertEquals(total, rec.lastBytes)
        assertNotNull(rec.lastEstimate)
        assertEquals(total.toDouble(), rec.lastEstimate!!.toDouble(), total / 100.0)
        assertTrue(rec.progress.map { it[0] }.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test fun `postProcess dipakai sebelum menyimpan`() {
        val t = RoutedHttpTransport()
        serveAll(t, 2)
        run(t, (0 until 2).map { seg(it) }, postProcess = { it.copyOfRange(2, it.size) })
        assertArrayEquals(data(0).copyOfRange(2, data(0).size), files.doneFile(0).readBytes())
    }

    @Test fun `kegagalan postProcess pasti tidak diulang dan menyebut nomor segmen`() {
        val t = RoutedHttpTransport()
        serveAll(t, 3)
        val result = run(
            t, (0 until 3).map { seg(it) }, parallelism = 1,
            postProcess = { if (it.size == data(1).size) throw SegmentPostProcessException("isi rusak") else it },
        )
        assertTrue("dapat $result", result is SegmentResult.Failed)
        assertTrue((result as SegmentResult.Failed).message.contains("segmen 2"))
        assertTrue(result.message.contains("isi rusak"))
        assertTrue(sleeps.isEmpty()) // tanpa percobaan ulang
        assertEquals(1, t.requests.count { it.url == url(1) })
    }

    @Test fun `segmen PNG palsu dibersihkan lewat PngMaskStripper`() {
        val t = RoutedHttpTransport()
        val payloads = (0 until 3).map { id.yomi.app.download.testutil.FakePng.ts(12 + it, seed = it) }
        for (i in 0 until 3) t.serve(url(i), id.yomi.app.download.testutil.FakePng.wrap(payloads[i], ffPadding = i))
        val result = run(t, (0 until 3).map { seg(it) }, postProcess = PngMaskStripper::process)
        assertTrue(result is SegmentResult.Completed)
        for (i in 0 until 3) assertArrayEquals(payloads[i], files.doneFile(i).readBytes())
        assertEquals(payloads.sumOf { it.size }.toLong(), (result as SegmentResult.Completed).totalBytes)
    }

    // ------------------------------------------------------------ byterange

    @Test fun `segmen byterange meminta Range dan menyimpan potongan yang benar`() {
        val whole = ByteArray(300_000) { (it * 5).toByte() }
        val t = RoutedHttpTransport()
        t.serve("https://cdn.site/f.ts", whole)
        val segments = (0 until 3).map {
            HlsSegment(it, it.toLong(), "https://cdn.site/f.ts", 4.0, ByteRange(100_000, it * 100_000L), null, null, false)
        }
        assertTrue(run(t, segments) is SegmentResult.Completed)
        for (i in 0 until 3) assertArrayEquals(whole.copyOfRange(i * 100_000, (i + 1) * 100_000), files.doneFile(i).readBytes())
        assertTrue(t.requests.all { it.rangeStart != null })
    }

    @Test fun `server mengabaikan Range pada segmen byterange gagal dengan pesan`() {
        val t = RoutedHttpTransport()
        t.serve("https://cdn.site/f.ts", ByteArray(1000)).supportsRange = false
        val segments = listOf(HlsSegment(0, 0, "https://cdn.site/f.ts", 4.0, ByteRange(500, 0), null, null, false))
        val result = run(t, segments)
        assertTrue(result is SegmentResult.Failed)
        assertTrue((result as SegmentResult.Failed).message.contains("Range"))
    }

    // ------------------------------------------------------------ enkripsi

    private val key = ByteArray(16) { (it * 11 + 3).toByte() }

    @Test fun `segmen AES-128 didekripsi dan kunci diambil sekali`() {
        val t = RoutedHttpTransport()
        val hlsKey = HlsKey("AES-128", "https://cdn.site/k.bin", null, null)
        for (i in 0 until 5) t.serve(url(i), encrypt(data(i), key, hlsKey.ivFor(i.toLong())))
        t.serve("https://cdn.site/k.bin", key)
        val result = run(t, (0 until 5).map { seg(it, key = hlsKey) }, parallelism = 4)
        assertTrue(result is SegmentResult.Completed)
        assertStored(5)
        assertEquals(1, t.requests.count { it.url == "https://cdn.site/k.bin" })
    }

    @Test fun `IV dari playlist dipakai`() {
        val t = RoutedHttpTransport()
        val ivHex = "000102030405060708090a0b0c0d0e0f"
        val hlsKey = HlsKey("AES-128", "https://cdn.site/k.bin", ivHex, null)
        t.serve(url(0), encrypt(data(0), key, hlsKey.ivFor(0)))
        t.serve("https://cdn.site/k.bin", key)
        assertTrue(run(t, listOf(seg(0, key = hlsKey))) is SegmentResult.Completed)
        assertStored(1)
    }

    @Test fun `kunci salah gagal dengan pesan dekripsi`() {
        val t = RoutedHttpTransport()
        val hlsKey = HlsKey("AES-128", "https://cdn.site/k.bin", null, null)
        t.serve(url(0), encrypt(data(0), key, hlsKey.ivFor(0)))
        t.serve("https://cdn.site/k.bin", ByteArray(16) { 1 })
        val result = run(t, listOf(seg(0, key = hlsKey)))
        assertTrue(result is SegmentResult.Failed)
        assertTrue((result as SegmentResult.Failed).message.contains("Dekripsi"))
    }

    @Test fun `kunci dengan panjang salah gagal`() {
        val t = RoutedHttpTransport()
        val hlsKey = HlsKey("AES-128", "https://cdn.site/k.bin", null, null)
        t.serve(url(0), encrypt(data(0), key, hlsKey.ivFor(0)))
        t.serve("https://cdn.site/k.bin", ByteArray(10))
        val result = run(t, listOf(seg(0, key = hlsKey)))
        assertTrue((result as SegmentResult.Failed).message.contains("Kunci"))
    }

    // ------------------------------------------------------------ kegagalan dan retry

    @Test fun `segmen 404 gagal dengan pesan menyebut nomor segmen`() {
        val t = RoutedHttpTransport()
        serveAll(t, 4)
        t.routes.remove(url(2))
        val result = run(t, (0 until 4).map { seg(it) })
        assertTrue(result is SegmentResult.Failed)
        val message = (result as SegmentResult.Failed).message
        assertTrue(message, message.contains("segmen 3"))
    }

    @Test fun `segmen terpotong diulang lalu berhasil`() {
        val t = RoutedHttpTransport()
        val route = t.serve(url(0), data(0))
        route.cutAfterBytes = 1000
        val rec = Recorder()
        val result = run(t, listOf(seg(0)), parallelism = 1, recorder = rec)
        assertTrue(result is SegmentResult.Completed)
        assertStored(1)
        assertEquals(1, rec.retries.get())
        assertEquals(1, sleeps.size)
        // byte dari percobaan yang gagal tidak ikut dihitung
        assertEquals(data(0).size.toLong(), rec.lastBytes)
    }

    @Test fun `ruang habis saat menulis menjeda`() {
        val t = RoutedHttpTransport()
        serveAll(t, 3)
        val failing = object : SegmentStore(File(root, "segments")) {
            override fun writeDone(index: Int, data: ByteArray) {
                if (index == 1) throw IOException("write failed: ENOSPC (No space left on device)")
                super.writeDone(index, data)
            }
        }
        val result = run(t, (0 until 3).map { seg(it) }, parallelism = 1, store = failing)
        assertTrue(result is SegmentResult.Paused)
        assertTrue((result as SegmentResult.Paused).reason.contains("Ruang"))
    }

    // ------------------------------------------------------------ link kedaluwarsa

    private fun expireOldHost(t: RoutedHttpTransport) {
        t.intercept = { spec -> if (spec.url.contains("old.site")) FakeResponse(403, emptyMap(), ByteArray(0), null) else null }
    }

    @Test fun `link kedaluwarsa meminta daftar segmen baru sekali untuk semua pekerja`() {
        val t = RoutedHttpTransport()
        serveAll(t, 8, host = "old.site")
        serveAll(t, 8, host = "new.site")
        expireOldHost(t)
        val refreshed = AtomicInteger()
        val result = run(
            t, (0 until 8).map { seg(it, host = "old.site") }, parallelism = 4,
            refresher = { refreshed.incrementAndGet(); (0 until 8).map { seg(it, host = "new.site") } },
        )
        assertTrue(result is SegmentResult.Completed)
        assertStored(8)
        assertEquals(1, refreshed.get())
    }

    @Test fun `pekerja yang gagal bersamaan memakai satu hasil refresh`() {
        val t = RoutedHttpTransport()
        serveAll(t, 8, host = "old.site")
        serveAll(t, 8, host = "new.site")
        expireOldHost(t)
        val refreshed = AtomicInteger()
        val result = run(
            t, (0 until 8).map { seg(it, host = "old.site") }, parallelism = 4,
            refresher = {
                refreshed.incrementAndGet()
                kotlinx.coroutines.delay(150) // semua pekerja sudah menabrak 403 sebelum refresh selesai
                (0 until 8).map { seg(it, host = "new.site") }
            },
        )
        assertTrue(result is SegmentResult.Completed)
        assertStored(8)
        assertEquals(1, refreshed.get())
    }

    @Test fun `link kedaluwarsa tanpa link baru gagal`() {
        val t = RoutedHttpTransport()
        serveAll(t, 2, host = "old.site")
        expireOldHost(t)
        val result = run(t, (0 until 2).map { seg(it, host = "old.site") })
        assertTrue(result is SegmentResult.Failed)
        assertTrue((result as SegmentResult.Failed).message.contains("kedaluwarsa"))
    }

    @Test fun `daftar segmen baru dengan jumlah berbeda ditolak`() {
        val t = RoutedHttpTransport()
        serveAll(t, 3, host = "old.site")
        serveAll(t, 3, host = "new.site")
        expireOldHost(t)
        val result = run(
            t, (0 until 3).map { seg(it, host = "old.site") },
            refresher = { (0 until 2).map { seg(it, host = "new.site") } },
        )
        assertTrue(result is SegmentResult.Failed)
    }
}
