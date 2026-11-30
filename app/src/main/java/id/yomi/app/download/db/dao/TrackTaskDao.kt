// app/src/main/java/id/yomi/app/download/db/dao/TrackTaskDao.kt
package id.yomi.app.download.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import id.yomi.app.download.db.entity.TrackTaskEntity
import id.yomi.app.download.model.PartStatus
import kotlinx.coroutines.flow.Flow

/** Akses tabel track (video, audio, subtitle) milik sebuah task. */
@Dao
interface TrackTaskDao {

    @Insert
    suspend fun insert(track: TrackTaskEntity): Long

    @Insert
    suspend fun insertAll(tracks: List<TrackTaskEntity>): List<Long>

    @Update
    suspend fun update(track: TrackTaskEntity)

    @Query("SELECT * FROM track_tasks WHERE taskId = :taskId ORDER BY trackIndex")
    suspend fun getByTask(taskId: Long): List<TrackTaskEntity>

    @Query("SELECT * FROM track_tasks WHERE taskId = :taskId ORDER BY trackIndex")
    fun observeByTask(taskId: Long): Flow<List<TrackTaskEntity>>

    @Query("UPDATE track_tasks SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: PartStatus)

    @Query("UPDATE track_tasks SET totalParts = :totalParts WHERE id = :id")
    suspend fun setTotalParts(id: Long, totalParts: Int)

    @Query("UPDATE track_tasks SET bytesDone = :bytesDone WHERE id = :id")
    suspend fun setBytesDone(id: Long, bytesDone: Long)

    /** Dipakai saat playlist diambil ulang dan track direncanakan lagi. Bagian ikut terhapus (CASCADE). */
    @Query("DELETE FROM track_tasks WHERE taskId = :taskId")
    suspend fun deleteByTask(taskId: Long)
}
