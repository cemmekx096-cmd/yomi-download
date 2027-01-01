// app/src/main/java/id/yomi/app/download/manager/HttpTaskExecutor.kt
package id.yomi.app.download.manager

import id.yomi.app.download.db.entity.DownloadTaskEntity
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
import id.yomi.app.download.http.LinkRefresher
import id.yomi.app.download.http.RangeDownloadListener
import id.yomi.app.download.http.RangeDownloadParams
import id.yomi.app.download.http.RangeResult
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.mux.MuxStep
import id.yomi.app.download.mux.MuxStepResult
import id.yomi.app.download.mux.Muxer
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.retry.RetryPolicy
import id.yomi.app.download.storage.SpaceGuard
import id.yomi.app.download.tracks.ExtraFetcher
import id.yomi.app.download.tracks.ExtraTrackDownloader
import id.yomi.app.download.tracks.MultiTrackProgress
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
 * HLS: playlist diambil dan dinilai dulu. Satu file besar diunduh seperti file biasa; banyak segmen
 * diunduh paralel ke folder segmen lalu digabung ([HlsSegmentDownloader], [SegmentStore]); yang ditolak
 * kebijakan ditandai gagal dengan pesan jelas. Gagal mengambil playlist karena jaringan tidak diulang otomatis;
 * pengguna bisa memakai Coba lagi. Link kedaluwarsa (401, 403, 410) pada playlist diminta ulang sekali.
 *
 * Task multi-track (kolom extraTracks terisi): audio dan subtitle diunduh dulu oleh [ExtraTracksRunner],
 * lalu video seperti biasa dengan progres gabungan ([MultiTrackProgress]). Saat video dipindah ke folder
 * judul, track tambahan ikut dipindah ke sebelahnya. Audio atau subtitle bermasalah menjeda task
 * dengan pertanyaan (lihat TrackFailurePolicy).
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
    extraFetcher: ExtraFetcher = ExtraTrackDownloader(transport, config, policy, sleeper, log),
    muxer: Muxer? = null,
) : TaskExecutor {

    private val extras = ExtraTracksRunner(store, extraFetcher, live, log)
    private val muxStep: MuxStep? = muxer?.let { MuxStep(it, log) }

    /** Progres gabungan task multi-track yang sedang berjalan, beserta nomor track video di dalamnya. */
    private class MultiState(val tracker: MultiTrackProgress, val videoIndex: Int)

    private val multi = ConcurrentHashMap<Long, MultiState>()

    override suspend fun run(taskId: Long) {
        val task = store.get(taskId) ?: return
        if (task.status != DownloadStatus.RUNNING) {
            log("task #$taskId berstatus ${task.status}, dilewati")
            return
        }
        try {
            if (task.extraTrackList().isNotEmpty() && !prepareExtras(task)) return
            if (task.type.isHls) executeHls(task) else execute(task, LinkInfo(task.mediaUrl, task.headerMap())) { linkSource.refresh(task) }
        } finally {
            multi.remove(taskId)
            live.remove(taskId)
        }
    }

    /** Mengunduh audio dan subtitle lebih dulu. False bila task sudah dijeda atau digagalkan. */
    private suspend fun prepareExtras(task: DownloadTaskEntity): Boolean {
        val dir = try {
            files.tempFile(task).parentFile
        } catch (e: IOException) {
            null
        }
        if (dir == null) {
            store.transition(task.id, DownloadStatus.FAILED, "Tidak bisa menyiapkan folder sementara.")
            return false
        }
        val specs = task.extraTrackList()
        val tracker = MultiTrackProgress(specs.map { it.kind } + TrackKind.VIDEO)
        multi[task.id] = MultiState(tracker, specs.size)
        return extras.run(task, dir, tracker)
    }

    /** Melaporkan progres video; untuk task multi-track digabung dengan track tambahan. */
    private fun report(taskId: Long, done: Long, total: Long?) {
        val state = multi[taskId]
        if (state == null) {
            live.update(taskId, done, total)
            return
        }
        state.tracker.update(state.videoIndex, done, total)
        live.update(taskId, state.tracker.bytesDone(), state.tracker.bytesTotal())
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
            is HlsPlan.PerSegment -> executeSegments(task, plan, planner)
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
        val params = RangeDownloadParams(link, temp, maxConnections = connections, resume = store.loadResume(taskId)) { remaining ->
            SpaceGuard.pauseMessage(remaining, files.freeBytes(task))
        }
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
                report(taskId, totalDone, totalBytes.get())
            }

            override fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) {
                log("task #$taskId: ${error.kind} (percobaan $attempt), ulang dalam $delayMs ms")
            }
        }

        val result = flushing(taskId, buffer) { downloader.download(params, listener) }

        when (result) {
            is RangeResult.Completed -> complete(task, temp)
            is RangeResult.Paused -> store.transition(taskId, DownloadStatus.PAUSED, result.reason)
            is RangeResult.Failed -> store.transition(taskId, DownloadStatus.FAILED, result.message)
        }
    }

    /**
     * Unduhan per segmen: segmen paralel ke folder segmen di samping file sementara (resume = segmen yang
     * sudah selesai di disk dilewati), digabung berurutan ke file sementara, lalu diselesaikan seperti
     * file biasa. Progres disimpan tanpa rincian potongan karena resume tidak bergantung pada database.
     */
    private suspend fun executeSegments(task: DownloadTaskEntity, plan: HlsPlan.PerSegment, planner: HlsPlanner) {
        val taskId = task.id
        val temp = try {
            files.tempFile(task)
        } catch (e: IOException) {
            store.transition(taskId, DownloadStatus.FAILED, "Tidak bisa menyiapkan folder sementara: ${e.message}")
            return
        }
        val segments = plan.playlist.segments
        val segmentStore = SegmentStore(File(temp.parentFile, "segments"))
        val refresher: suspend () -> List<HlsSegment>? = {
            val fresh = linkSource.refresh(task)
            if (fresh == null) null else (planner.plan(fresh) as? HlsPlan.PerSegment)?.playlist?.segments
        }
        val params = SegmentDownloadParams(
            segments = segments,
            headers = plan.playlistLink.headers,
            files = segmentStore,
            parallelism = config.settings.connectionsPerFile,
            refresher = refresher,
            postProcess = PngMaskStripper::process, // hanya mengubah segmen yang berupa PNG palsu
        )
        val downloader = HlsSegmentDownloader(transport, config.limiter, config.hostLimiter, policy, sleeper, log = log)
        val buffer = PersistBuffer()
        val listener = object : SegmentListener {
            override fun onProgress(doneSegments: Int, totalSegments: Int, bytesDone: Long, estimatedTotal: Long?) {
                buffer.progress(bytesDone, emptyMap())
                report(taskId, bytesDone, estimatedTotal)
            }

            override fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) {
                log("task #$taskId: ${error.kind} (percobaan $attempt), ulang dalam $delayMs ms")
            }
        }

        when (val result = flushing(taskId, buffer) { downloader.download(params, listener) }) {
            is SegmentResult.Paused -> store.transition(taskId, DownloadStatus.PAUSED, result.reason)
            is SegmentResult.Failed -> store.transition(taskId, DownloadStatus.FAILED, result.message)
            is SegmentResult.Completed -> {
                val merged = withContext(Dispatchers.IO) {
                    try {
                        segmentStore.merge(segments.size, temp)
                        null
                    } catch (e: IOException) {
                        e
                    }
                }
                if (merged != null) {
                    if (DownloadError.fromThrowable(merged).kind == ErrorKind.DISK_FULL) {
                        store.transition(taskId, DownloadStatus.PAUSED, "Ruang penyimpanan habis saat menggabungkan segmen.")
                    } else {
                        store.transition(taskId, DownloadStatus.FAILED, "Gagal menggabungkan segmen: ${merged.message}")
                    }
                    return
                }
                segmentStore.clear()
                complete(task, temp)
            }
        }
    }

    /** Menjalankan [block] sambil menyimpan isi [buffer] tiap [flushIntervalMs]; simpan terakhir tetap jalan walau dibatalkan (pause). */
    private suspend fun <T> flushing(taskId: Long, buffer: PersistBuffer, block: suspend () -> T): T = coroutineScope {
        val ticker = launch {
            while (isActive) {
                delay(flushIntervalMs)
                flush(taskId, buffer)
            }
        }
        try {
            block()
        } finally {
            ticker.cancel()
            withContext(NonCancellable) { flush(taskId, buffer) }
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

    /** Memindahkan audio dan subtitle ke sebelah video; masalahnya hanya menjadi peringatan. */
    private suspend fun attachExtras(task: DownloadTaskEntity, temp: File, finalFile: File) {
        val dir = temp.parentFile ?: return
        val problems = extras.finish(task, dir, finalFile)
        if (problems.isNotEmpty()) store.setWarning(task.id, (listOfNotNull(task.warningMessage) + problems).joinToString(" "))
    }

    /**
     * Bila ada [muxStep] dan track tambahan: gabung jadi satu mkv. Gagal menggabung bukan kegagalan task;
     * video dan track dipindah terpisah seperti biasa dan peringatan dicatat.
     */
    private suspend fun tryMux(task: DownloadTaskEntity, temp: File): MuxStepResult.Muxed? {
        val step = muxStep ?: return null
        val dir = temp.parentFile ?: return null
        return when (val result = step.run(task, temp, dir)) {
            is MuxStepResult.Muxed -> result
            is MuxStepResult.NothingToMux -> null
            is MuxStepResult.Failed -> {
                log("task #${task.id}: gabung gagal: ${result.message}")
                store.setWarning(
                    task.id,
                    (listOfNotNull(task.warningMessage) + "Gagal menggabung audio/subtitle ke satu file; disimpan terpisah.").joinToString(" "),
                )
                null
            }
        }
    }

    /** Tidak bisa dibatalkan di tengah: file yang sudah dipindah harus tercatat selesai. */
    private suspend fun complete(task: DownloadTaskEntity, temp: File) = withContext(NonCancellable) {
        val hasExtras = task.extraTrackList().isNotEmpty()
        val muxed = if (hasExtras) tryMux(task, temp) else null
        val finalFile = try {
            if (muxed != null) files.finalize(task.copy(fileName = muxed.fileName), muxed.file) else files.finalize(task, temp)
        } catch (e: IOException) {
            store.transition(task.id, DownloadStatus.FAILED, "Gagal memindahkan file hasil: ${e.message}")
            return@withContext
        }
        muxed?.consumed?.forEach { it.delete() }
        if (hasExtras) attachExtras(task, temp, finalFile)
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
