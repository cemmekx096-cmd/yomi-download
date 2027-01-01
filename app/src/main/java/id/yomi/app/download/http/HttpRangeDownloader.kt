// app/src/main/java/id/yomi/app/download/http/HttpRangeDownloader.kt
package id.yomi.app.download.http

import id.yomi.app.download.chunk.ChunkPlanner
import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.ProbeResult
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryPolicy
import java.io.File
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mengunduh satu file HTTP ke [RangeDownloadParams.target]:
 *  1. probe URL (Range, ukuran, validator);
 *  2. bila Range didukung dan ukuran diketahui: bagi menjadi potongan, tiap potongan di koroutine
 *     sendiri menulis langsung ke posisinya (tanpa merge); selain itu satu koneksi tanpa Range;
 *  3. tiap kegagalan ditangani RetryPolicy (ulang dengan jeda, link baru, mulai dari nol, satu koneksi);
 *  4. dilanjutkan dari [ResumeState] bila validator dan ukuran masih sama.
 *
 * Pembatalan (pause atau cancel) lewat pembatalan koroutine; byte yang sudah tertulis tetap tercatat
 * lewat [RangeDownloadListener.onProgress] terakhir. Tidak menyentuh database atau Android.
 */
class HttpRangeDownloader(
    private val transport: HttpTransport,
    private val limiter: RateLimiter,
    private val hostLimiter: HostLimiter,
    private val policy: RetryPolicy = RetryPolicy(),
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val bufferSize: Int = 64 * 1024,
    private val progressIntervalMs: Long = 500L,
    private val clock: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
) {
    private val prober = HttpProber(transport, clock)
    private val chunkTransfer = ChunkTransfer(transport, limiter, bufferSize, clock)
    private val wholeTransfer = WholeTransfer(transport, limiter, bufferSize, clock)

    suspend fun download(params: RangeDownloadParams, listener: RangeDownloadListener): RangeResult {
        var forceFresh = false
        var forceSingle = false
        var restarts = 0
        while (true) {
            try {
                return attempt(params, listener, forceFresh, forceSingle)
            } catch (signal: DownloadSignal) {
                when (signal.kind) {
                    DownloadSignal.Kind.TERMINAL -> return signal.result!!
                    DownloadSignal.Kind.RESTART -> forceFresh = true
                    DownloadSignal.Kind.SINGLE -> { forceFresh = true; forceSingle = true }
                }
                if (++restarts > MAX_RESTARTS) {
                    val error = DownloadError(ErrorKind.VALIDATOR_CHANGED, "File di server terus berubah")
                    return RangeResult.Failed(error, "Unduhan diulang dari nol terlalu sering karena file di server berubah.")
                }
            }
        }
    }

    // ---------------------------------------------------------------- satu putaran

    private suspend fun attempt(params: RangeDownloadParams, listener: RangeDownloadListener, forceFresh: Boolean, forceSingle: Boolean): RangeResult {
        val runner = RetryRunner(policy, params.link, hostLimiter, sleeper, listener, log)
        val probe = runner.run("probe") { info, _ -> prober.probe(info.url, info.headers) }
        log("probe: status=${probe.statusCode} ukuran=${probe.contentLength} range=${probe.acceptsRanges} validator=${probe.validator()}")
        val total = probe.contentLength
        return if (!forceSingle && probe.canUseMultiConnection && total != null) {
            multi(params, listener, runner, probe, total, forceFresh)
        } else {
            single(params, listener, runner, probe)
        }
    }

    private suspend fun multi(
        params: RangeDownloadParams,
        listener: RangeDownloadListener,
        runner: RetryRunner,
        probe: ProbeResult,
        total: Long,
        forceFresh: Boolean,
    ): RangeResult {
        val resume = params.resume?.takeIf { !forceFresh && canResume(it, probe, total, params.target) }
        if (params.resume != null && resume == null) log("resume dibuang (validator, ukuran, atau file berubah), mulai dari nol")
        val chunks = resume?.chunks ?: ChunkPlanner.plan(total, params.maxConnections, params.minChunkBytes)
        listener.onPlan(DownloadPlan(total, probe.validator(), true, chunks))
        val alreadyDone = resume?.doneByChunk?.values?.sum() ?: 0L
        params.spaceCheck(total - alreadyDone)?.let { return RangeResult.Paused(it) }
        val tracker = ProgressTracker(chunks.map { it.index }, resume?.doneByChunk ?: emptyMap(), listener, progressIntervalMs, clock)
        log("mulai: ${chunks.size} potongan, sudah ${tracker.total()} dari $total byte")

        RangeSink(params.target, total).use { sink ->
            try {
                coroutineScope {
                    for (chunk in chunks) {
                        if (tracker.doneOf(chunk.index) >= chunk.length) continue
                        launch { downloadChunk(chunk, runner, probe, sink, tracker) }
                    }
                }
                sink.flush()
            } finally {
                tracker.flush()
            }
            if (tracker.total() != total || sink.length() != total) {
                val error = DownloadError(ErrorKind.UNKNOWN, "Ukuran hasil tidak sesuai")
                return RangeResult.Failed(error, "Ukuran file hasil (${sink.length()}) tidak sama dengan yang diharapkan ($total).")
            }
        }
        return RangeResult.Completed(total)
    }

    private suspend fun downloadChunk(chunk: ChunkRange, runner: RetryRunner, probe: ProbeResult, sink: RangeSink, tracker: ProgressTracker) {
        runner.run("potongan ${chunk.index}") { info, progressed ->
            hostLimiter.withPermit(info.url) {
                chunkTransfer.transfer(info.url, info.headers, chunk, tracker.doneOf(chunk.index), probe.ifRangeValue(), sink) { n ->
                    tracker.add(chunk.index, n)
                    progressed()
                }
            }
        }
    }

    private suspend fun single(params: RangeDownloadParams, listener: RangeDownloadListener, runner: RetryRunner, probe: ProbeResult): RangeResult {
        val total = probe.contentLength?.takeIf { it > 0 }
        val chunks = if (total != null) listOf(ChunkRange(0, 0, total - 1)) else emptyList()
        listener.onPlan(DownloadPlan(total, probe.validator(), probe.acceptsRanges, chunks))
        total?.let { size -> params.spaceCheck(size)?.let { return RangeResult.Paused(it) } }
        val tracker = ProgressTracker(listOf(0), emptyMap(), listener, progressIntervalMs, clock)
        log("mulai: satu koneksi, ukuran=$total")

        try {
            val written = runner.run("unduhan utuh") { info, progressed ->
                tracker.reset(0)
                RangeSink(params.target, 0L).use { sink ->
                    hostLimiter.withPermit(info.url) {
                        wholeTransfer.transfer(info.url, info.headers, sink) { n ->
                            tracker.add(0, n)
                            progressed()
                        }
                    }.also { sink.flush() }
                }
            }
            return RangeResult.Completed(written)
        } finally {
            tracker.flush()
        }
    }

    /** Resume hanya dipakai bila semuanya cocok: ukuran, validator, rencana menutup seluruh file, dan file ada sepanjang itu. */
    private fun canResume(resume: ResumeState, probe: ProbeResult, total: Long, target: File): Boolean =
        resume.totalBytes == total &&
            resume.validator == probe.validator() &&
            resume.chunks.isNotEmpty() &&
            resume.chunks.sumOf { it.length } == total &&
            target.isFile && target.length() == total

    private companion object {
        const val MAX_RESTARTS = 2
    }
}
