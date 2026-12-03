// app/src/main/java/id/yomi/app/download/manager/HttpTaskExecutor.kt
package id.yomi.app.download.manager

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.hls.HlsPlan
import id.yomi.app.download.hls.HlsPlanner
import id.yomi.app.download.http.HttpRangeDownloader
import id.yomi.app.download.http.LinkHolder
import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.http.LinkRefresher
import id.yomi.app.download.http.RangeDownloadListener
import id.yomi.app.download.http.RangeDownloadParams
import id.yomi.app.download.http.RangeResult
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryPolicy
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Meminta link baru dari sumber (resolveMedia) untuk task ini. Null bila tidak ada atau gagal.
 * Link yang dikembalikan adalah link yang sama jenisnya dengan task.mediaUrl: untuk task HLS berarti
 * alamat playlist, bukan alamat segmen.
 */
fun interface LinkSource {
    suspend fun refresh(task: DownloadTaskEntity): LinkInfo?
}

/**
 * Menjalankan satu task unduhan HTTP, termasuk HLS yang ternyata satu file besar (lihat [HlsPlanner]).
 * Menghubungkan pengunduh ke penyimpanan:
 *  - membaca keadaan resume dari [TaskStore] dan menyimpan rencana serta progres secara berkala;
 *  - saat selesai memindahkan file ke folder judul dan menandai task COMPLETED;
 *  - saat dibatalkan (pause atau cancel) menyimpan progres terakhir dan tidak mengubah status;
 *  - menulis FAILED atau PAUSED sesuai hasil pengunduh.
 *
 * HLS: playlist diambil dan dinilai dulu. Satu file besar diunduh seperti file biasa; yang ditolak
 * kebijakan atau berisi banyak segmen terpisah ditandai gagal dengan pesan jelas (unduhan per segmen
 * menyusul di D4 bagian berikutnya). Gagal mengambil playlist karena jaringan tidak diulang otomatis;
 * pengguna bisa memakai Coba lagi. Link kedaluwarsa (401, 403, 410) pada playlist diminta ulang sekali.
 */
class HttpTaskExecutor(
    private val store: TaskStore,
    private val files: TaskFiles,
    private val transport: HttpTransport,
    private val config: EngineConfig,
    private val live: LiveProgress,
    private val linkSource: LinkSource = LinkSource { null },
    private val onCompleted: suspend (DownloadTaskEntity, File) -> Unit = { _, _ -> },
    private val policy: RetryPolicy = RetryPolicy(),
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
    private val flushIntervalMs: Long = 1_000L,
    private val log: (String) -> Unit = {},
) : TaskExecutor {

    override suspend fun run(taskId: Long) {
        val task = store.get(taskId) ?: return
        if (task.status != DownloadStatus.RUNNING) {
            log("task #$taskId berstatus ${task.status}, dilewati")
            return
        }
        try {
            if (task.type.isHls) executeHls(task) else execute(task, LinkInfo(task.mediaUrl, task.headerMap())) { linkSource.refresh(task) }
        } finally {
            live.remove(taskId)
        }
    }

    private suspend fun executeHls(task: DownloadTaskEntity) {
        val planner = HlsPlanner(transport, log = log)
        val start = LinkInfo(task.mediaUrl, task.headerMap())
        var plan = planner.plan(start)
        if (plan is HlsPlan.Failed && plan.error.kind == ErrorKind.LINK_EXPIRED) {
            log("task #${task.id}: playlist ditolak, meminta link baru")
            val fresh = linkSource.refresh(task)
            if (fresh != null) plan = planner.plan(fresh)
        }
        when (plan) {
            is HlsPlan.SingleFile -> {
                // Bila link file kedaluwarsa di tengah jalan, playlist diambil ulang dari sumber lalu direncanakan lagi.
                val refresher = LinkRefresher {
                    val fresh = linkSource.refresh(task)
                    if (fresh == null) null else (planner.plan(fresh) as? HlsPlan.SingleFile)?.link
                }
                execute(task, plan.link, refresher)
            }
            is HlsPlan.PerSegment -> store.transition(
                task.id,
                DownloadStatus.FAILED,
                "Playlist ini berisi ${plan.playlist.segments.size} segmen terpisah. Unduhan per segmen menyusul di tahap berikutnya.",
            )
            is HlsPlan.Rejected -> store.transition(task.id, DownloadStatus.FAILED, plan.message)
            is HlsPlan.Failed -> store.transition(task.id, DownloadStatus.FAILED, plan.error.message)
        }
    }

    private suspend fun execute(task: DownloadTaskEntity, initial: LinkInfo, refresher: LinkRefresher) {
        val taskId = task.id
        val temp = try {
            files.tempFile(task)
        } catch (e: IOException) {
            store.transition(taskId, DownloadStatus.FAILED, "Tidak bisa menyiapkan folder sementara: ${e.message}")
            return
        }
        val link = LinkHolder(initial, refresher)
        val connections = if (task.type == DownloadType.HTTP_SINGLE) 1 else config.settings.connectionsPerFile
        val params = RangeDownloadParams(link, temp, maxConnections = connections, resume = store.loadResume(taskId))
        val downloader = HttpRangeDownloader(transport, config.limiter, config.hostLimiter, policy, sleeper, log = log)

        val buffer = PersistBuffer()
        val totalBytes = AtomicReference<Long?>(task.bytesTotal)
        val listener = object : RangeDownloadListener {
            override fun onPlan(plan: DownloadPlan) {
                totalBytes.set(plan.totalBytes)
                buffer.plan(plan)
            }

            override fun onProgress(totalDone: Long, doneByChunk: Map<Int, Long>) {
                buffer.progress(totalDone, doneByChunk)
                live.update(taskId, totalDone, totalBytes.get())
            }

            override fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) {
                log("task #$taskId: ${error.kind} (percobaan $attempt), ulang dalam $delayMs ms")
            }
        }

        val result = coroutineScope {
            val ticker = launch {
                while (isActive) {
                    delay(flushIntervalMs)
                    flush(taskId, buffer)
                }
            }
            try {
                downloader.download(params, listener)
            } finally {
                ticker.cancel()
                // Tetap menyimpan progres terakhir walau dibatalkan (pause), supaya bisa dilanjutkan.
                withContext(NonCancellable) { flush(taskId, buffer) }
            }
        }

        when (result) {
            is RangeResult.Completed -> complete(task, temp)
            is RangeResult.Paused -> store.transition(taskId, DownloadStatus.PAUSED, result.reason)
            is RangeResult.Failed -> store.transition(taskId, DownloadStatus.FAILED, result.message)
        }
    }

    /** Kegagalan menyimpan tidak boleh menghentikan unduhan; yang hilang hanya kemampuan resume. */
    private suspend fun flush(taskId: Long, buffer: PersistBuffer) {
        val snapshot = buffer.take()
        if (snapshot.isEmpty) return
        try {
            snapshot.plan?.let { store.savePlan(taskId, it) }
            snapshot.progress?.let { store.saveProgress(taskId, it.byChunk, it.total) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("task #$taskId: gagal menyimpan progres: $e")
        }
    }

    /** Tidak bisa dibatalkan di tengah: file yang sudah dipindah harus tercatat selesai. */
    private suspend fun complete(task: DownloadTaskEntity, temp: File) = withContext(NonCancellable) {
        val finalFile = try {
            files.finalize(task, temp)
        } catch (e: IOException) {
            store.transition(task.id, DownloadStatus.FAILED, "Gagal memindahkan file hasil: ${e.message}")
            return@withContext
        }
        if (!store.markCompleted(task.id, finalFile.path, finalFile.length())) {
            log("task #${task.id}: markCompleted ditolak (mungkin dibatalkan bersamaan)")
            return@withContext
        }
        files.deleteTemp(task)
        try {
            onCompleted(task, finalFile)
        } catch (e: Exception) {
            log("task #${task.id}: onCompleted gagal: $e") // unduhan tetap dianggap selesai
        }
    }
}
