// app/src/main/java/id/yomi/app/download/db/dao/PartStateDao.kt
package id.yomi.app.download.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.yomi.app.download.db.entity.PartStateEntity
import id.yomi.app.download.model.PartStatus
import kotlinx.coroutines.flow.Flow

/** Hitungan bagian satu task, untuk ringkasan segmen di lembar Info. */
data class PartCounts(
    val total: Int,
    val done: Int,
    val running: Int,
    val failed: Int,
)

/**
 * Akses tabel bagian unduhan (segmen HLS atau chunk file biasa). Tabel ini bisa berisi ribuan
 * baris per task, jadi penulisan progres harus di-throttle oleh pemanggil.
 */
@Dao
interface PartStateDao {

    @Insert
    suspend fun insertAll(parts: List<PartStateEntity>)

    @Update
    suspend fun update(part: PartStateEntity)

    @Query("SELECT * FROM part_states WHERE trackId = :trackId ORDER BY partIndex")
    suspend fun getByTrack(trackId: Long): List<PartStateEntity>

    /** Bagian yang belum selesai, itulah yang dikerjakan saat resume. */
    @Query("SELECT * FROM part_states WHERE trackId = :trackId AND status != 'DONE' ORDER BY partIndex")
    suspend fun getUnfinished(trackId: Long): List<PartStateEntity>

    @Query("SELECT * FROM part_states WHERE trackId = :trackId ORDER BY partIndex")
    fun observeByTrack(trackId: Long): Flow<List<PartStateEntity>>

    /** Semua bagian satu task berurutan menurut track lalu bagian (peta kotak segmen dan daftar koneksi). */
    @Query(
        "SELECT p.* FROM part_states p INNER JOIN track_tasks t ON t.id = p.trackId " +
            "WHERE t.taskId = :taskId ORDER BY t.trackIndex, p.partIndex",
    )
    fun observeByTask(taskId: Long): Flow<List<PartStateEntity>>

    @Query(
        "SELECT COUNT(*) AS total, " +
            "COALESCE(SUM(CASE WHEN p.status = 'DONE' THEN 1 ELSE 0 END), 0) AS done, " +
            "COALESCE(SUM(CASE WHEN p.status = 'RUNNING' THEN 1 ELSE 0 END), 0) AS running, " +
            "COALESCE(SUM(CASE WHEN p.status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failed " +
            "FROM part_states p INNER JOIN track_tasks t ON t.id = p.trackId WHERE t.taskId = :taskId",
    )
    fun observeCounts(taskId: Long): Flow<PartCounts>

    @Query("UPDATE part_states SET bytesDone = :bytesDone, status = :status, attempts = :attempts WHERE id = :id")
    suspend fun setProgress(id: Long, bytesDone: Long, status: PartStatus, attempts: Int)

    /**
     * Saat resume atau app dibuka ulang: bagian yang tertinggal RUNNING (karena terputus) kembali
     * PENDING. bytesDone tidak diubah; pengunduh yang menentukan apakah melanjutkan atau mengulang.
     */
    @Query(
        "UPDATE part_states SET status = 'PENDING' WHERE status = 'RUNNING' " +
            "AND trackId IN (SELECT id FROM track_tasks WHERE taskId = :taskId)",
    )
    suspend fun resetRunning(taskId: Long): Int
}

