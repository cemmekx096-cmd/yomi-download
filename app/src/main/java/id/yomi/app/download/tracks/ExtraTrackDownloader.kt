// app/src/main/java/id/yomi/app/download/tracks/ExtraTrackDownloader.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.hls.HlsPlan
import id.yomi.app.download.hls.HlsPlanner
import id.yomi.app.download.hls.HlsSegment
import id.yomi.app.download.hls.HlsSegmentDownloader
import id.yomi.app.download.hls.PngMaskStripper
import id.yomi.app.download.hls.SegmentDownloadParams
import id.yomi.app.download.hls.SegmentListener
import id.yomi.app.download.hls.SegmentResult
import id.yomi.app.download.hls.SegmentStore
import id.yomi.app.download.http.HttpRangeDownloader
import id.yomi.app.download.http.LinkHolder
import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.http.RangeDownloadListener
import id.yomi.app.download.http.RangeDownloadParams
import id.yomi.app.download.http.RangeResult
import id.yomi.app.download.manager.EngineConfig
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryPolicy
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Hasil mengunduh satu track tambahan. */
sealed interface ExtraResult {
    data class Completed(val size: Long) : ExtraResult

    /** Perlu jeda (contoh ruang habis); bukan kegagalan. */
    data class Paused(val reason: String) : ExtraResult

    /** [error] dipakai [TrackFailurePolicy] untuk memutuskan peringatan atau gagal. */
    data class Failed(val error: DownloadError) : ExtraResult
}

fun interface ExtraProgress {
    fun onProgress(done: Long, total: Long?)
}

/** Pengunduh satu track tambahan; antarmuka ini membuat penyusun tugas bisa dites tanpa jaringan. */
fun interface ExtraFetcher {
    suspend fun download(spec: TrackSpec, headers: Map<String, String>, target: File, progress: ExtraProgress): ExtraResult
}

/**
 * Mengunduh satu track tambahan (audio atau subtitle) ke satu file, dengan satu koneksi. Link
 * langsung (file) diunduh lewat [HttpRangeDownloader]; link m3u8 direncanakan dulu lewat [HlsPlanner]
 * (satu file besar atau banyak segmen yang digabung). Tidak ada resume: pemanggil membuang sisa
 * unduhan sebelumnya dan mengulang dari awal, karena track tambahan kecil dibanding video.
 *
 * Link kedaluwarsa tidak diminta ulang ke sumber (belum ada jalurnya); track dengan link ditolak
 * dilaporkan sebagai gagal dan kebijakan jenis track yang menentukan akibatnya.
 * Pembatalan lewat pembatalan koroutine. Tanpa Android.
 */
class ExtraTrackDownloader(
    private val transport: HttpTransport,
    private val config: EngineConfig,
    private val policy: RetryPolicy = RetryPolicy(),
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val log: (String) -> Unit = {},
) : ExtraFetcher {
    override suspend fun download(spec: TrackSpec, headers: Map<String, String>, target: File, progress: ExtraProgress): ExtraResult {
        if (LocalFileLink.isLocal(spec.url)) return copyLocal(spec, target, progress)
        val start = LinkInfo(spec.url, headers)
        if (!spec.hls) return downloadFile(start, target, progress)
        val planner = HlsPlanner(transport, log = log)
        return when (val plan = planner.plan(start)) {
            is HlsPlan.SingleFile -> downloadFile(plan.link, target, progress)
            is HlsPlan.PerSegment -> downloadSegments(plan, target, progress)
            is HlsPlan.Rejected -> ExtraResult.Failed(DownloadError(ErrorKind.UNKNOWN, plan.message))
            is HlsPlan.Failed -> ExtraResult.Failed(plan.error)
        }
    }

    /** Track yang sudah ada di perangkat (subtitle dari extension): cukup disalin. */
    private suspend fun copyLocal(spec: TrackSpec, target: File, progress: ExtraProgress): ExtraResult =
        withContext(Dispatchers.IO) {
            when (val r = LocalTrackFiles.copy(spec.url, target)) {
                is LocalCopyResult.Copied -> {
                    progress.onProgress(r.size, r.size)
                    ExtraResult.Completed(r.size)
                }
                LocalCopyResult.Missing ->
                    ExtraResult.Failed(DownloadError(ErrorKind.NOT_FOUND, "File track lokal tidak ditemukan"))
                is LocalCopyResult.Failed -> ExtraResult.Failed(DownloadError.fromThrowable(r.error))
            }
        }

    private suspend fun downloadFile(link: LinkInfo, target: File, progress: ExtraProgress): ExtraResult {
        target.delete()
        val total = java.util.concurrent.atomic.AtomicReference<Long?>(null)
        val listener = object : RangeDownloadListener {
            override fun onPlan(plan: id.yomi.app.download.http.DownloadPlan) {
                total.set(plan.totalBytes)
            }

            override fun onProgress(totalDone: Long, doneByChunk: Map<Int, Long>) = progress.onProgress(totalDone, total.get())
        }
        val params = RangeDownloadParams(LinkHolder(link), target, maxConnections = 1)
        val downloader = HttpRangeDownloader(transport, config.limiter, config.hostLimiter, policy, sleeper, log = log)
        return when (val r = downloader.download(params, listener)) {
            is RangeResult.Completed -> ExtraResult.Completed(target.length())
            is RangeResult.Paused -> ExtraResult.Paused(r.reason)
            is RangeResult.Failed -> ExtraResult.Failed(r.error)
        }
    }

    private suspend fun downloadSegments(plan: HlsPlan.PerSegment, target: File, progress: ExtraProgress): ExtraResult {
        val segments: List<HlsSegment> = plan.playlist.segments
        val store = SegmentStore(File(target.parentFile, target.name + "_segments"))
        store.clear()
        val params = SegmentDownloadParams(
            segments = segments,
            headers = plan.playlistLink.headers,
            files = store,
            parallelism = 1,
            postProcess = PngMaskStripper::process,
        )
        val listener = object : SegmentListener {
            override fun onProgress(doneSegments: Int, totalSegments: Int, bytesDone: Long, estimatedTotal: Long?) =
                progress.onProgress(bytesDone, estimatedTotal)
        }
        val downloader = HlsSegmentDownloader(transport, config.limiter, config.hostLimiter, policy, sleeper, log = log)
        return when (val r = downloader.download(params, listener)) {
            is SegmentResult.Paused -> ExtraResult.Paused(r.reason)
            is SegmentResult.Failed -> ExtraResult.Failed(DownloadError(ErrorKind.UNKNOWN, r.message))
            is SegmentResult.Completed -> {
                val error = withContext(Dispatchers.IO) {
                    try {
                        target.delete()
                        store.merge(segments.size, target)
                        null
                    } catch (e: IOException) {
                        e
                    }
                }
                if (error != null) {
                    ExtraResult.Failed(DownloadError.fromThrowable(error))
                } else {
                    store.clear()
                    ExtraResult.Completed(target.length())
                }
            }
        }
    }
}
