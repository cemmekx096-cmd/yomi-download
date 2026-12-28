// app/src/main/java/id/yomi/app/adapter/DownloadAdapter.kt
package id.yomi.app.adapter

import android.util.Log
import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DownloadManager
import id.yomi.app.contract.DownloadOptions
import id.yomi.app.contract.DownloadRequest
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.download.DownloadEngine
import id.yomi.app.download.model.DownloadStatus as EngineStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Menyambungkan mesin unduhan ke kontrak [DownloadManager] untuk tab Unduhan baru.
 *
 * Yang sudah nyata: antrean, selesai, rincian, jeda/lanjut/ulang/batal, urutan, hapus dari daftar,
 * hapus file. `options`, `enqueue`, dan `deleteEpisodeDownload` masih [NotWiredDownloads] (Batch 71,
 * bersama halaman Anime); menambah unduhan sementara lewat layar uji unduhan.
 */
class DownloadAdapter(
    private val engine: DownloadEngine,
    private val fallback: DownloadManager = NotWiredDownloads(),
    private val tickMillis: Long = 500L,
    /** Meminta link ke sumber untuk dialog Unduh; null = belum tersambung. */
    private val setup: DownloadSetup? = null,
) : DownloadManager by fallback {

    override suspend fun options(episodeId: EpisodeId): DownloadOptions =
        setup?.options(episodeId) ?: fallback.options(episodeId)

    override suspend fun enqueue(requests: List<DownloadRequest>): List<TaskId> =
        setup?.enqueue(requests) ?: fallback.enqueue(requests)


    /** Angka byte dan kecepatan hidup tidak ada di database, jadi daftar disegarkan berkala selama ada yang berjalan. */
    private fun ticker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(tickMillis)
        }
    }

    private fun idOf(id: TaskId): Long? = id.value.toLongOrNull().also {
        if (it == null) Log.w(TAG, "id tugas bukan angka: ${id.value}")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeQueue(): Flow<List<TaskState>> =
        combine(
            engine.repository.observeQueue().flatMapLatest { list ->
                if (list.any { it.status == EngineStatus.RUNNING }) ticker().map { list } else flowOf(list)
            },
            engine.manager.networkBlocked,
        ) { list, blocked ->
            list.mapIndexedNotNull { index, task ->
                DownloadMapping.taskState(task, engine.live.snapshot(task.id), index + 1, blocked)
            }
        }.distinctUntilChanged()

    override fun observeCompleted(): Flow<List<DatedGroup<CompletedDownload>>> =
        engine.repository.observeCompleted()
            .map { list -> DownloadMapping.completedGroups(list, engine.storage::fileExists) }
            .flowOn(Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeDetail(id: TaskId): Flow<TaskDetail?> {
        val taskId = idOf(id) ?: return flowOf(null)
        return combine(
            engine.repository.observeTask(taskId),
            engine.database.partStateDao().observeByTask(taskId),
            engine.repository.observeQueue(),
            engine.manager.networkBlocked,
        ) { task, parts, queue, blocked -> Quad(task, parts, queue, blocked) }
            .flatMapLatest { (task, parts, queue, blocked) ->
                if (task == null) {
                    flowOf<TaskDetail?>(null)
                } else {
                    val position = queue.indexOfFirst { it.id == taskId } + 1
                    val frames = if (task.status == EngineStatus.RUNNING) ticker() else flowOf(Unit)
                    frames.map { DownloadMapping.detail(task, engine.live.snapshot(taskId), position, parts, blocked) }
                }
            }
            .distinctUntilChanged()
    }

    override suspend fun pause(id: TaskId) { idOf(id)?.let { engine.manager.pause(it) } }
    override suspend fun resume(id: TaskId) { idOf(id)?.let { engine.manager.resume(it) } }
    override suspend fun retry(id: TaskId) { idOf(id)?.let { engine.manager.retry(it) } }
    override suspend fun continueWithoutTrack(id: TaskId) { idOf(id)?.let { engine.manager.continueWithoutTrack(it) } }
    override suspend fun cancel(id: TaskId) { idOf(id)?.let { engine.manager.cancel(it) } }
    override suspend fun moveUp(id: TaskId) { idOf(id)?.let { engine.manager.moveUp(it) } }
    override suspend fun moveDown(id: TaskId) { idOf(id)?.let { engine.manager.moveDown(it) } }
    override suspend fun pauseAll() = engine.manager.pauseAll()
    override suspend fun resumeAll() = engine.manager.resumeAll()
    override suspend fun cancelAll() = engine.manager.cancelAll()

    /** Kontrak memakai id anime pustaka ("sumber:alamat"); mesin memakai "sumber/alamat". */
    override suspend fun cancelAllForSeries(seriesId: SeriesId) =
        engine.manager.cancelAllForSeries(DownloadMapping.downloadSeriesIdOf(seriesId.value))

    override suspend fun removeFromCompleted(ids: Set<TaskId>) {
        engine.repository.removeCompleted(completedIds(ids))
    }

    override suspend fun deleteFiles(ids: Set<TaskId>) {
        val numeric = completedIds(ids)
        for (id in numeric) {
            val task = engine.repository.get(id) ?: continue
            if (task.status != EngineStatus.COMPLETED) continue
            val ok = engine.storage.deleteFinalFile(task)
            Log.i(TAG, "hapus file #$id: ${if (ok) "berhasil" else "gagal"}")
        }
        engine.repository.removeCompleted(numeric)
    }

    override suspend fun clearCompleted() {
        val all = engine.repository.observeCompleted().first().map { it.id }
        engine.repository.removeCompleted(all)
    }

    /**
     * Dari halaman anime: hapus unduhan satu episode. Yang selesai: file dihapus lalu barisnya dikeluarkan
     * dari daftar; yang masih antre, berjalan, dijeda, atau gagal: dibatalkan (file sementara ikut hilang).
     */
    override suspend fun deleteEpisodeDownload(episodeId: EpisodeId) {
        val tasks = engine.repository.tasksForEpisode(episodeId.value)
        val finished = tasks.filter { it.status == EngineStatus.COMPLETED }
        for (task in finished) engine.storage.deleteFinalFile(task)
        engine.repository.removeCompleted(finished.map { it.id })
        tasks.filter { it.status != EngineStatus.COMPLETED && it.status != EngineStatus.CANCELED }
            .forEach { engine.manager.cancel(it.id) }
        Log.i(TAG, "hapus unduhan episode ${episodeId.value}: ${tasks.size} task")
    }

    /** Hanya id angka; id yang bukan angka dilewati. */
    private fun completedIds(ids: Set<TaskId>): List<Long> = ids.mapNotNull { idOf(it) }

    /** Path file hasil unduhan terbaru untuk satu episode bila file masih ada; selain itu null. */
    suspend fun playableFile(episodeId: String): String? {
        val path = engine.repository.completedForEpisode(episodeId)?.finalUri ?: return null
        return path.takeIf { engine.storage.fileExists(it) }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val TAG = "YomiDownloadAdapter"
    }
}
