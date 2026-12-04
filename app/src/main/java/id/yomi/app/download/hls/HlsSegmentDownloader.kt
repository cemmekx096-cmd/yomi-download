// app/src/main/java/id/yomi/app/download/hls/HlsSegmentDownloader.kt
package id.yomi.app.download.hls

import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryDecision
import id.yomi.app.download.retry.RetryPolicy
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SegmentDownloadParams(
    val segments: List<HlsSegment>,
    val headers: Map<String, String>,
    val files: SegmentStore,
    val parallelism: Int,
    /** Mengambil ulang daftar segmen (URL baru) dari sumber saat link kedaluwarsa. Null bila tidak bisa. */
    val refresher: suspend () -> List<HlsSegment>? = { null },
    /** Dipanggil pada isi segmen setelah dekripsi dan sebelum disimpan. Titik pasang untuk pembersihan data. */
    val postProcess: (ByteArray) -> ByteArray = { it },
)

interface SegmentListener {
    /** [estimatedTotal] adalah perkiraan ukuran akhir dari rata-rata sejauh ini, null bila belum ada segmen selesai. */
    fun onProgress(doneSegments: Int, totalSegments: Int, bytesDone: Long, estimatedTotal: Long?)

    fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) {}
}

sealed interface SegmentResult {
    data class Completed(val totalBytes: Long) : SegmentResult

    data class Paused(val reason: String) : SegmentResult

    data class Failed(val message: String) : SegmentResult
}

/**
 * Mengunduh segmen HLS paralel ke [SegmentStore]: pool pekerja sebanyak [SegmentDownloadParams.parallelism],
 * retry per segmen lewat [RetryPolicy], dekripsi AES-128, dan resume (segmen yang sudah selesai di
 * disk dilewati). Saat link kedaluwarsa, daftar segmen diambil ulang sekali untuk semua pekerja.
 *
 * Satu segmen ditampung di memori (batas [MAX_SEGMENT_BYTES]); segmen HLS biasanya hanya beberapa MB.
 * Penggabungan bukan tugas kelas ini (lihat [SegmentStore.merge]).
 */
class HlsSegmentDownloader(
    private val transport: HttpTransport,
    private val limiter: RateLimiter,
    private val hostLimiter: HostLimiter,
    private val policy: RetryPolicy = RetryPolicy(),
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
) {
    /** Hentian dengan hasil jadi; dilempar dari pekerja dan ditangkap di [download]. */
    private class Terminal(val result: SegmentResult) : Exception(null, null, false, false)

    private class Snapshot(val segments: List<HlsSegment>, val version: Int)

    suspend fun download(params: SegmentDownloadParams, listener: SegmentListener): SegmentResult {
        if (params.segments.isEmpty()) return SegmentResult.Failed("Tidak ada segmen untuk diunduh.")
        return try {
            Session(params, listener).run()
        } catch (t: Terminal) {
            t.result
        }
    }

    private inner class Session(val p: SegmentDownloadParams, val listener: SegmentListener) {
        val total = p.segments.size
        val totalDurationMs = p.segments.sumOf { (it.durationSec * 1000).toLong() }
        @Volatile var snapshot = Snapshot(p.segments, 0)
        val refreshMutex = Mutex()
        val keyMutex = Mutex()
        val keys = ConcurrentHashMap<String, ByteArray>()
        val doneBytes = AtomicLong(0)
        val inflight = AtomicLong(0)
        val doneCount = AtomicInteger(0)
        val doneDurationMs = AtomicLong(0)
        val lastReport = AtomicLong(0)

        suspend fun run(): SegmentResult {
            val done = p.files.scanDone(total)
            for ((index, size) in done) {
                doneBytes.addAndGet(size)
                doneCount.incrementAndGet()
                doneDurationMs.addAndGet((p.segments[index].durationSec * 1000).toLong())
            }
            log("segmen: ${done.size} dari $total sudah selesai di disk, paralel ${p.parallelism}")
            report(force = true)
            val pending = (0 until total).filter { it !in done }
            if (pending.isEmpty()) return SegmentResult.Completed(doneBytes.get())

            val queue = Channel<Int>(Channel.UNLIMITED)
            pending.forEach { queue.trySend(it) }
            queue.close()
            coroutineScope {
                repeat(minOf(p.parallelism.coerceAtLeast(1), pending.size)) {
                    launch { for (index in queue) downloadOne(index) }
                }
            }
            return SegmentResult.Completed(doneBytes.get())
        }

        // ---------------------------------------------------------------- satu segmen

        suspend fun downloadOne(index: Int) {
            retrying("segmen ${index + 1}") { snap ->
                val segment = snap.segments[index]
                var attemptBytes = 0L
                try {
                    val raw = fetch(segment) { n ->
                        attemptBytes += n
                        inflight.addAndGet(n.toLong())
                        report(force = false)
                    }
                    val decrypted = decryptIfNeeded(segment, raw)
                    val data = try {
                        p.postProcess(decrypted)
                    } catch (e: SegmentPostProcessException) {
                        // kegagalan pasti pada isi segmen; mengulang unduhan tidak akan mengubah hasilnya
                        throw Terminal(SegmentResult.Failed("segmen ${index + 1}: ${e.message}"))
                    }
                    p.files.writeDone(index, data)
                    inflight.addAndGet(-attemptBytes)
                    doneBytes.addAndGet(data.size.toLong())
                    doneCount.incrementAndGet()
                    doneDurationMs.addAndGet((segment.durationSec * 1000).toLong())
                    report(force = true)
                } catch (e: Throwable) {
                    if (attemptBytes > 0 && !finished(index)) inflight.addAndGet(-attemptBytes)
                    throw e
                }
            }
        }

        private fun finished(index: Int) = p.files.doneFile(index).let { it.isFile && it.length() > 0L }

        suspend fun fetch(segment: HlsSegment, onBytes: (Int) -> Unit): ByteArray =
            hostLimiter.withPermit(segment.uri) {
                val range = segment.byteRange
                val spec = if (range != null) {
                    HttpRequestSpec(segment.uri, p.headers, range.offset, range.endExclusive - 1)
                } else {
                    HttpRequestSpec(segment.uri, p.headers)
                }
                val response = transport.execute(spec)
                val handle = coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) response.close() }
                try {
                    validate(response, range != null)
                    val expected = range?.length ?: response.headers["content-length"]?.toLongOrNull()
                    if (expected != null && expected > MAX_SEGMENT_BYTES) {
                        throw Terminal(SegmentResult.Failed("Segmen terlalu besar ($expected byte)."))
                    }
                    withContext(Dispatchers.IO) { readAll(response, expected, onBytes) }
                } finally {
                    handle?.dispose()
                    response.close()
                }
            }

        private suspend fun readAll(response: HttpResponse, expected: Long?, onBytes: (Int) -> Unit): ByteArray {
            val out = ByteArrayOutputStream(expected?.toInt() ?: 256 * 1024)
            val buffer = ByteArray(64 * 1024)
            var received = 0L
            while (expected == null || received < expected) {
                coroutineContext.ensureActive()
                val want = if (expected == null) buffer.size else minOf(buffer.size.toLong(), expected - received).toInt()
                val n = response.read(buffer, 0, want)
                if (n < 0) break
                if (n == 0) continue
                limiter.acquire(n)
                out.write(buffer, 0, n)
                received += n
                onBytes(n)
                if (received > MAX_SEGMENT_BYTES) throw Terminal(SegmentResult.Failed("Segmen terlalu besar."))
            }
            if (expected != null && received != expected) throw EOFException("Segmen terpotong (diterima $received dari $expected byte)")
            if (received == 0L) throw EOFException("Segmen kosong")
            return out.toByteArray()
        }

        private fun validate(response: HttpResponse, ranged: Boolean) {
            val code = response.statusCode
            if (code == 206 || (code == 200 && !ranged)) return
            if (code == 200) {
                throw DownloadFailure(DownloadError(ErrorKind.RANGE_NOT_SUPPORTED, "Server tidak mendukung Range untuk segmen", code))
            }
            val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], nowMillis())
            throw DownloadFailure(DownloadError.fromHttpStatus(code, retryAfter))
        }

        // ---------------------------------------------------------------- enkripsi

        private suspend fun decryptIfNeeded(segment: HlsSegment, data: ByteArray): ByteArray {
            val key = segment.key ?: return data
            val keyUri = key.uri ?: throw Terminal(SegmentResult.Failed("Alamat kunci enkripsi tidak ada."))
            val keyBytes = keyFor(keyUri)
            return try {
                SegmentCrypto.decrypt(data, keyBytes, key.ivFor(segment.sequenceNumber))
            } catch (e: SegmentDecryptException) {
                throw Terminal(SegmentResult.Failed("Segmen ${segment.index + 1}: ${e.message}"))
            }
        }

        private suspend fun keyFor(uri: String): ByteArray {
            keys[uri]?.let { return it }
            return keyMutex.withLock {
                keys[uri] ?: fetchKey(uri).also { keys[uri] = it }
            }
        }

        private suspend fun fetchKey(uri: String): ByteArray = hostLimiter.withPermit(uri) {
            val response = transport.execute(HttpRequestSpec(uri, p.headers))
            try {
                val code = response.statusCode
                if (code !in 200..299) {
                    val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], nowMillis())
                    throw DownloadFailure(DownloadError.fromHttpStatus(code, retryAfter))
                }
                val bytes = withContext(Dispatchers.IO) {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(1024)
                    while (out.size() <= 1024) {
                        val n = response.read(buffer, 0, buffer.size)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                    out.toByteArray()
                }
                if (bytes.size != 16) throw Terminal(SegmentResult.Failed("Kunci enkripsi tidak valid (${bytes.size} byte, seharusnya 16)."))
                bytes
            } finally {
                response.close()
            }
        }

        // ---------------------------------------------------------------- retry

        suspend fun <T> retrying(label: String, block: suspend (Snapshot) -> T): T {
            var attempt = 0
            var refreshes = 0
            while (true) {
                val snap = snapshot
                try {
                    return block(snap)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Terminal) {
                    throw e
                } catch (e: Exception) {
                    val error = DownloadFailure.errorOf(e)
                    attempt++
                    when (val decision = policy.decide(error, attempt, refreshes)) {
                        is RetryDecision.RetryAfter -> {
                            log("$label: ${error.kind} (percobaan $attempt), ulang dalam ${decision.delayMs} ms")
                            listener.onRetry(error, attempt, decision.delayMs)
                            sleeper(decision.delayMs)
                        }
                        is RetryDecision.RefreshLink -> {
                            refreshes++
                            if (!refresh(snap.version)) {
                                throw Terminal(SegmentResult.Failed("$label: link kedaluwarsa dan tidak bisa diperbarui (${error.message})."))
                            }
                        }
                        is RetryDecision.Pause -> throw Terminal(SegmentResult.Paused(decision.reason))
                        is RetryDecision.Fail -> throw Terminal(SegmentResult.Failed("$label: ${decision.reason}"))
                        is RetryDecision.RestartFromZero, is RetryDecision.UseSingleConnection ->
                            throw Terminal(SegmentResult.Failed("$label: ${error.message}"))
                        is RetryDecision.Stop -> throw CancellationException("Dibatalkan")
                    }
                }
            }
        }

        /** Mengambil daftar segmen baru sekali untuk semua pekerja yang melihat versi lama. */
        suspend fun refresh(seenVersion: Int): Boolean = refreshMutex.withLock {
            if (snapshot.version > seenVersion) return@withLock true
            val fresh = p.refresher() ?: return@withLock false
            if (fresh.size != snapshot.segments.size) {
                log("daftar segmen baru berjumlah ${fresh.size}, semula ${snapshot.segments.size}; ditolak")
                return@withLock false
            }
            snapshot = Snapshot(fresh, snapshot.version + 1)
            keys.clear()
            true
        }

        // ---------------------------------------------------------------- progres

        fun report(force: Boolean) {
            val now = nowMillis()
            val last = lastReport.get()
            if (!force && (now - last < REPORT_INTERVAL_MS || !lastReport.compareAndSet(last, now))) return
            if (force) lastReport.set(now)
            val finishedBytes = doneBytes.get()
            val doneMs = doneDurationMs.get()
            val estimate = if (doneMs > 0 && finishedBytes > 0) finishedBytes * totalDurationMs / doneMs else null
            listener.onProgress(doneCount.get(), total, finishedBytes + inflight.get(), estimate)
        }
    }

    companion object {
        const val MAX_SEGMENT_BYTES = 128L * 1024 * 1024
        private const val REPORT_INTERVAL_MS = 250L
    }
}
