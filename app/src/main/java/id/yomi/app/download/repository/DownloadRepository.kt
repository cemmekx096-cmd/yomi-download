// app/src/main/java/id/yomi/app/download/repository/DownloadRepository.kt
package id.yomi.app.download.repository

import android.util.Log
import androidx.room.withTransaction
import id.yomi.app.download.db.YomiDatabase
import id.yomi.app.download.db.dao.DownloadedSeriesRow
import id.yomi.app.download.db.dao.TaskOrderRow
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.OrderChange
import id.yomi.app.download.manager.OrderedItem
import id.yomi.app.download.manager.QueueOrder
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.storage.StoragePaths
import kotlinx.coroutines.flow.Flow

/**
 * Pintu tunggal ke database unduhan. Semua perubahan yang menyentuh lebih dari satu baris atau
 * lebih dari satu tabel berjalan dalam satu transaksi, jadi database tidak pernah berada di
 * keadaan setengah jadi. Tidak ada logika jaringan di sini.
 *
 * Perubahan status selalu lewat [transition], yang menolak perpindahan yang tidak sah
 * (aturannya ada di DownloadStatus.canTransitionTo).
 */
class DownloadRepository(
    private val db: YomiDatabase,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val tasks = db.downloadTaskDao()
    private val parts = db.partStateDao()

    // ------------------------------------------------------------ membuat task

    /**
     * Membuat task untuk tiap [newTasks], berurutan menurut urutan daftar (nomor antrean berurutan).
     * Mengembalikan id task untuk tiap masukan, sama urutannya.
     *
     * Bila episode itu sudah punya task yang masih berjalan, antre, dijeda, atau menggabungkan,
     * task lama dipakai dan tidak dibuat yang baru (aman dipanggil dua kali). Task GAGAL tidak
     * dihitung; untuk mencoba lagi pakai [transition] ke QUEUED.
     */
    suspend fun enqueue(newTasks: List<NewTask>): List<Long> = db.withTransaction {
        val now = clock()
        var order = QueueOrder.nextOrder(listOf(tasks.maxQueueOrder()))
        val ids = ArrayList<Long>(newTasks.size)
        for (newTask in newTasks) {
            val existing = tasks.findInProgressByEpisode(newTask.episodeId)
            if (existing != null) {
                Log.i(TAG, "enqueue: episode ${newTask.episodeId} sudah punya task #${existing.id}, dipakai lagi")
                ids += existing.id
                continue
            }
            val folder = StoragePaths.seriesFolderName(newTask.seriesTitle)
            val paths = StoragePaths.planPaths(
                seriesTitle = newTask.seriesTitle,
                episodeNumber = newTask.episodeNumber,
                episodeTitle = newTask.episodeTitle,
                extension = newTask.outputExtension,
                existingNames = tasks.fileNamesInFolder(folder),
                taskId = 0L, // tempDir diisi setelah id diketahui
            )
            val entity = TaskFactory.build(newTask, paths, order, now)
            val id = tasks.insert(entity)
            tasks.update(TaskFactory.withTempDir(entity, id))
            Log.i(TAG, "enqueue: task #$id ${paths.seriesFolder}/${paths.fileName} urutan=$order status=${entity.status}")
            ids += id
            order++
        }
        ids
    }

    // ------------------------------------------------------------ status

    /** Pindah status bila sah. Mengembalikan true bila berhasil. [error] dipakai untuk FAILED. */
    suspend fun transition(id: Long, to: DownloadStatus, error: String? = null): Boolean = db.withTransaction {
        val current = tasks.get(id)
        if (current == null) {
            Log.w(TAG, "transition: task #$id tidak ada")
            return@withTransaction false
        }
        if (!current.status.canTransitionTo(to)) {
            Log.w(TAG, "transition: #$id ${current.status} -> $to ditolak")
            return@withTransaction false
        }
        tasks.setStatus(id, to, error, clock())
        Log.i(TAG, "transition: #$id ${current.status} -> $to")
        true
    }

    /** Menandai selesai (RUNNING atau MERGING ke COMPLETED) dan mencatat file jadi. */
    suspend fun markCompleted(id: Long, finalUri: String, sizeBytes: Long): Boolean = db.withTransaction {
        val current = tasks.get(id) ?: return@withTransaction false
        if (!current.status.canTransitionTo(DownloadStatus.COMPLETED)) {
            Log.w(TAG, "markCompleted: #$id ${current.status} -> COMPLETED ditolak")
            return@withTransaction false
        }
        tasks.markCompleted(id, finalUri, sizeBytes, clock())
        Log.i(TAG, "markCompleted: #$id $finalUri ($sizeBytes byte)")
        true
    }

    /** Menulis progres. Panggil dengan throttle (lihat ProgressThrottle di D2), bukan tiap byte. */
    suspend fun updateProgress(id: Long, bytesDone: Long, bytesTotal: Long?) {
        tasks.setProgress(id, bytesDone, bytesTotal, clock())
    }

    /**
     * Saat app dibuka ulang: task RUNNING atau MERGING yang terputus kembali ke antrean, dan bagian
     * yang tertinggal RUNNING kembali PENDING. Mengembalikan jumlah task yang dipulihkan.
     */
    suspend fun recoverInterrupted(): Int = db.withTransaction {
        val interrupted = tasks.getOrderRows()
            .filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.MERGING }
        interrupted.forEach { parts.resetRunning(it.id) }
        val count = tasks.requeueInterrupted(clock())
        if (count > 0) Log.i(TAG, "recoverInterrupted: $count task kembali ke antrean")
        count
    }

    // ------------------------------------------------------------ menghapus (batal)

    /** Menghapus task beserta track dan bagiannya. Mengembalikan task yang dihapus, untuk membersihkan file. */
    suspend fun delete(id: Long): DownloadTaskEntity? = db.withTransaction {
        val task = tasks.get(id) ?: return@withTransaction null
        tasks.delete(id)
        Log.i(TAG, "delete: task #$id")
        task
    }

    /** Menghapus semua task satu anime yang belum selesai (menu "Batal semua untuk anime ini"). */
    suspend fun deleteUnfinishedForSeries(seriesId: String): List<DownloadTaskEntity> = db.withTransaction {
        val unfinished = tasks.getBySeries(seriesId).filter { it.status != DownloadStatus.COMPLETED }
        if (unfinished.isNotEmpty()) tasks.deleteAll(unfinished.map { it.id })
        Log.i(TAG, "deleteUnfinishedForSeries: $seriesId, ${unfinished.size} task")
        unfinished
    }

    /** Menghapus semua task yang belum selesai ("Batal semua"). */
    suspend fun deleteAllUnfinished(): List<DownloadTaskEntity> = db.withTransaction {
        val ids = tasks.getOrderRows().map { it.id }
        val removed = if (ids.isEmpty()) emptyList() else tasks.getAll(ids)
        if (ids.isNotEmpty()) tasks.deleteAll(ids)
        Log.i(TAG, "deleteAllUnfinished: ${removed.size} task")
        removed
    }

    /** Hapus dari daftar Selesai saja (baris dihapus, file tidak disentuh di sini). */
    suspend fun removeCompleted(ids: List<Long>) {
        if (ids.isNotEmpty()) tasks.deleteAll(ids)
    }

    // ------------------------------------------------------------ urutan antrean

    suspend fun moveUp(id: Long) = reorder(id, QueueOrder::moveUp)

    suspend fun moveDown(id: Long) = reorder(id, QueueOrder::moveDown)

    suspend fun moveToTop(id: Long) = reorder(id, QueueOrder::moveToTop)

    suspend fun moveToBottom(id: Long) = reorder(id, QueueOrder::moveToBottom)

    private suspend fun reorder(id: Long, compute: (List<OrderedItem>, Long) -> List<OrderChange>) {
        db.withTransaction {
            val items = tasks.getOrderRows().map { OrderedItem(it.id, it.queueOrder) }
            val changes = compute(items, id)
            val now = clock()
            changes.forEach { tasks.setQueueOrder(it.id, it.newOrder, now) }
            if (changes.isNotEmpty()) Log.i(TAG, "reorder: #$id, ${changes.size} nomor berubah")
        }
    }

    // ------------------------------------------------------------ membaca

    suspend fun get(id: Long): DownloadTaskEntity? = tasks.get(id)

    suspend fun getOrderRows(): List<TaskOrderRow> = tasks.getOrderRows()

    /** Semua task satu episode (semua status). */
    suspend fun tasksForEpisode(episodeId: String): List<DownloadTaskEntity> = tasks.tasksForEpisode(episodeId)

    /** Task selesai terbaru untuk satu episode, atau null. */
    suspend fun completedForEpisode(episodeId: String): DownloadTaskEntity? = tasks.findCompletedByEpisode(episodeId)

    fun observeTask(id: Long): Flow<DownloadTaskEntity?> = tasks.observe(id)

    fun observeQueue(): Flow<List<DownloadTaskEntity>> = tasks.observeQueue()

    fun observeCompleted(): Flow<List<DownloadTaskEntity>> = tasks.observeCompleted()

    fun observeBySeries(seriesId: String): Flow<List<DownloadTaskEntity>> = tasks.observeBySeries(seriesId)

    fun observeDownloadedSeries(): Flow<List<DownloadedSeriesRow>> = tasks.observeDownloadedSeries()

    /** Penjadwal mengamati ini dan memanggil TaskScheduler tiap kali ada perubahan. */
    fun observeOrderRows(): Flow<List<TaskOrderRow>> = tasks.observeOrderRows()

    private companion object {
        const val TAG = "DownloadRepository"
    }
}
