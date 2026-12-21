// app/src/main/java/id/yomi/app/download/db/dao/DownloadTaskDao.kt
package id.yomi.app.download.db.dao

import id.yomi.app.stats.DownloadStatsRow
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

/** Potret ringan untuk penjadwal dan pengurut antrean (tanpa kolom berat seperti header). */
data class TaskOrderRow(
    val id: Long,
    val status: DownloadStatus,
    val queueOrder: Long,
)

/** Satu baris Home > Unduhan: anime yang punya minimal satu episode selesai. */
data class DownloadedSeriesRow(
    val seriesId: String,
    val seriesTitle: String,
    val coverUrl: String?,
    val episodeCount: Int,
)

/**
 * Akses tabel task unduhan.
 *
 * Catatan nama status di query (QUEUED, COMPLETED, dan seterusnya): enum disimpan sebagai nama
 * konstanta oleh Converters, jadi nama itu tidak boleh berubah (dijaga DownloadEnumsTest).
 * Baris berstatus CANCELED seharusnya tidak ada (batal berarti baris dihapus); query tetap
 * menyingkirkannya supaya aman.
 */
@Dao
interface DownloadTaskDao {

    // ------------------------------------------------------------ tulis

    @Insert
    suspend fun insert(task: DownloadTaskEntity): Long

    @Update
    suspend fun update(task: DownloadTaskEntity)

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM download_tasks WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<Long>)

    @Query("UPDATE download_tasks SET status = :status, errorMessage = :error, updatedAtMillis = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: DownloadStatus, error: String?, now: Long)

    /** [warning] null menghapus peringatan. */
    @Query("UPDATE download_tasks SET warningMessage = :warning, updatedAtMillis = :now WHERE id = :id")
    suspend fun setWarning(id: Long, warning: String?, now: Long)

    /** [kind] adalah nama TrackKind; null berarti tidak menunggu keputusan. */
    @Query("UPDATE download_tasks SET pendingDecision = :kind, updatedAtMillis = :now WHERE id = :id")
    suspend fun setPendingDecision(id: Long, kind: String?, now: Long)

    @Query("UPDATE download_tasks SET queueOrder = :order, updatedAtMillis = :now WHERE id = :id")
    suspend fun setQueueOrder(id: Long, order: Long, now: Long)

    /** [bytesTotal] null berarti jangan ubah total yang sudah tercatat. */
    @Query(
        "UPDATE download_tasks SET bytesDone = :bytesDone, " +
            "bytesTotal = COALESCE(:bytesTotal, bytesTotal), updatedAtMillis = :now WHERE id = :id",
    )
    suspend fun setProgress(id: Long, bytesDone: Long, bytesTotal: Long?, now: Long)

    @Query(
        "UPDATE download_tasks SET status = 'COMPLETED', finalUri = :finalUri, bytesDone = :sizeBytes, " +
            "bytesTotal = :sizeBytes, errorMessage = NULL, completedAtMillis = :now, updatedAtMillis = :now " +
            "WHERE id = :id",
    )
    suspend fun markCompleted(id: Long, finalUri: String, sizeBytes: Long, now: Long)

    /** Saat app dibuka ulang: task yang terputus kembali ke antrean. Mengembalikan jumlah baris. */
    @Query("UPDATE download_tasks SET status = 'QUEUED', updatedAtMillis = :now WHERE status IN ('RUNNING', 'MERGING')")
    suspend fun requeueInterrupted(now: Long): Int

    // ------------------------------------------------------------ baca satu atau beberapa task

    @Query("SELECT * FROM download_tasks WHERE id = :id")
    suspend fun get(id: Long): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE id = :id")
    fun observe(id: Long): Flow<DownloadTaskEntity?>

    @Query("SELECT * FROM download_tasks WHERE id IN (:ids)")
    suspend fun getAll(ids: List<Long>): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE seriesId = :seriesId")
    suspend fun getBySeries(seriesId: String): List<DownloadTaskEntity>

    /** Untuk mencegah dua unduhan hidup bagi episode yang sama saat enqueue. */
    @Query(
        "SELECT * FROM download_tasks WHERE episodeId = :episodeId " +
            "AND status NOT IN ('COMPLETED', 'FAILED', 'CANCELED') LIMIT 1",
    )
    suspend fun findInProgressByEpisode(episodeId: String): DownloadTaskEntity?

    /** Unduhan selesai terbaru untuk satu episode (untuk memutar file hasil dari tab Selesai). */
    @Query(
        "SELECT * FROM download_tasks WHERE episodeId = :episodeId AND status = 'COMPLETED' " +
            "ORDER BY completedAtMillis DESC, id DESC LIMIT 1",
    )
    suspend fun findCompletedByEpisode(episodeId: String): DownloadTaskEntity?

    /** Semua task satu episode (semua status), untuk menghapus unduhan episode dari halaman anime. */
    @Query("SELECT * FROM download_tasks WHERE episodeId = :episodeId")
    suspend fun tasksForEpisode(episodeId: String): List<DownloadTaskEntity>

    // ------------------------------------------------------------ daftar untuk UI

    /** Tab Antrean: semua yang belum selesai, berurutan menurut nomor antrean. */
    @Query("SELECT * FROM download_tasks WHERE status NOT IN ('COMPLETED', 'CANCELED') ORDER BY queueOrder, id")
    fun observeQueue(): Flow<List<DownloadTaskEntity>>

    /** Tab Selesai: yang boleh dicatat (Mode penyamaran tidak muncul), terbaru dulu. */
    @Query(
        "SELECT * FROM download_tasks WHERE status = 'COMPLETED' AND recordInHistory = 1 " +
            "ORDER BY completedAtMillis DESC, id DESC",
    )
    fun observeCompleted(): Flow<List<DownloadTaskEntity>>

    /** Status unduhan tiap episode di halaman anime. */
    @Query("SELECT * FROM download_tasks WHERE seriesId = :seriesId AND status != 'CANCELED'")
    fun observeBySeries(seriesId: String): Flow<List<DownloadTaskEntity>>

    /** Home > Unduhan: tidak peduli Mode penyamaran, karena filenya memang ada di folder. */
    @Query(
        "SELECT seriesId, MAX(seriesTitle) AS seriesTitle, MAX(coverUrl) AS coverUrl, COUNT(*) AS episodeCount " +
            "FROM download_tasks WHERE status = 'COMPLETED' GROUP BY seriesId " +
            "ORDER BY MAX(completedAtMillis) DESC",
    )
    fun observeDownloadedSeries(): Flow<List<DownloadedSeriesRow>>

    /** Unduhan selesai dan gagal untuk layar Statistik. */
    @Query(
        "SELECT episodeId, status, bytesDone, createdAtMillis, completedAtMillis " +
            "FROM download_tasks WHERE status IN ('COMPLETED', 'FAILED')",
    )
    fun observeStatsRows(): Flow<List<DownloadStatsRow>>

    // ------------------------------------------------------------ penjadwalan dan antrean

    @Query("SELECT id, status, queueOrder FROM download_tasks WHERE status NOT IN ('COMPLETED', 'CANCELED')")
    suspend fun getOrderRows(): List<TaskOrderRow>

    /** Penjadwal mengamati ini dan memanggil TaskScheduler tiap kali ada perubahan. */
    @Query("SELECT id, status, queueOrder FROM download_tasks WHERE status NOT IN ('COMPLETED', 'CANCELED')")
    fun observeOrderRows(): Flow<List<TaskOrderRow>>

    @Query("SELECT COALESCE(MAX(queueOrder), 0) FROM download_tasks")
    suspend fun maxQueueOrder(): Long

    // ------------------------------------------------------------ penamaan file

    /** Nama file yang sudah dipakai (tidak peka huruf besar kecil) di satu folder judul. */
    @Query("SELECT fileName FROM download_tasks WHERE seriesFolder = :folder COLLATE NOCASE AND status != 'CANCELED'")
    suspend fun fileNamesInFolder(folder: String): List<String>
}
