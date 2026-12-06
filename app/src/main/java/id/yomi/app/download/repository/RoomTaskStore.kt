// app/src/main/java/id/yomi/app/download/repository/RoomTaskStore.kt
package id.yomi.app.download.repository

import android.util.Log
import androidx.room.withTransaction
import id.yomi.app.download.db.YomiDatabase
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.db.entity.PartStateEntity
import id.yomi.app.download.db.entity.TrackTaskEntity
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.http.ResumeState
import id.yomi.app.download.manager.SchedulableTask
import id.yomi.app.download.manager.TaskStore
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.storage.StoragePaths

/**
 * Implementasi [TaskStore] di atas Room. Urusan status, antrean, dan penghapusan diteruskan ke
 * [DownloadRepository]; kelas ini menambahkan penyimpanan rencana potongan dan progres, yaitu
 * satu track VIDEO per task dengan satu baris part_states per potongan Range.
 *
 * Logika pemetaan ada di [PlanCodec] (teruji di JVM). Kelas ini hanya menyambungkannya ke DAO
 * di dalam transaksi, jadi belum teruji di luar perangkat: ia baru terbukti lewat build dan
 * unduhan nyata. Validator (ETag atau Last-Modified) disimpan di kolom etag.
 */
class RoomTaskStore(
    private val db: YomiDatabase,
    private val repo: DownloadRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : TaskStore {

    private val tasks = db.downloadTaskDao()
    private val tracks = db.trackTaskDao()
    private val parts = db.partStateDao()

    override suspend fun get(id: Long): DownloadTaskEntity? = repo.get(id)

    override suspend fun schedulable(): List<SchedulableTask> =
        repo.getOrderRows().map { SchedulableTask(it.id, it.status, it.queueOrder) }

    override suspend fun idsForSeries(seriesId: String): List<Long> =
        tasks.getBySeries(seriesId)
            .filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.CANCELED }
            .map { it.id }

    override suspend fun transition(id: Long, to: DownloadStatus, error: String?): Boolean =
        repo.transition(id, to, error)

    override suspend fun markCompleted(id: Long, finalUri: String, sizeBytes: Long): Boolean =
        repo.markCompleted(id, finalUri, sizeBytes)

    override suspend fun setWarning(id: Long, warning: String?) = tasks.setWarning(id, warning, clock())

    override suspend fun setPendingDecision(id: Long, kind: TrackKind?) = tasks.setPendingDecision(id, kind?.name, clock())

    override suspend fun dropExtraTrack(id: Long, kind: TrackKind, warning: String): Boolean = db.withTransaction {
        val current = tasks.get(id) ?: return@withTransaction false
        val existed = current.extraTrackList().any { it.kind == kind }
        tasks.update(current.withoutExtraTrack(kind, warning, clock()))
        existed
    }

    override suspend fun recoverInterrupted(): Int = repo.recoverInterrupted()

    override suspend fun delete(id: Long): DownloadTaskEntity? = repo.delete(id)

    override suspend fun moveUp(id: Long) = repo.moveUp(id)

    override suspend fun moveDown(id: Long) = repo.moveDown(id)

    // ------------------------------------------------------------ rencana dan progres

    override suspend fun savePlan(id: Long, plan: DownloadPlan) {
        db.withTransaction {
            val task = tasks.get(id)
            if (task == null) {
                Log.w(TAG, "savePlan: task #$id tidak ada")
                return@withTransaction
            }
            tracks.deleteByTask(id)
            val chunks = PlanCodec.newParts(plan)
            val trackId = tracks.insert(
                TrackTaskEntity(
                    taskId = id,
                    trackIndex = 0,
                    kind = TrackKind.VIDEO,
                    url = task.mediaUrl,
                    totalParts = chunks.size,
                    tempFileName = StoragePaths.TEMP_MEDIA_FILE_NAME,
                ),
            )
            if (chunks.isNotEmpty()) {
                parts.insertAll(
                    chunks.map {
                        PartStateEntity(trackId = trackId, partIndex = it.index, rangeStart = it.start, rangeEnd = it.endInclusive)
                    },
                )
            }
            tasks.update(
                task.copy(
                    supportsResume = plan.supportsRange,
                    bytesTotal = plan.totalBytes ?: task.bytesTotal,
                    etag = plan.validator,
                    bytesDone = 0L,
                    updatedAtMillis = clock(),
                ),
            )
            Log.i(TAG, "savePlan: #$id ${chunks.size} potongan total=${plan.totalBytes} range=${plan.supportsRange}")
        }
    }

    override suspend fun saveProgress(id: Long, doneByChunk: Map<Int, Long>, totalDone: Long) {
        db.withTransaction {
            val track = tracks.getByTask(id).firstOrNull()
            if (track != null) {
                val rows = parts.getByTrack(track.id)
                val attempts = rows.associate { it.id to it.attempts }
                val stored = rows.map { StoredPart(it.id, it.partIndex, it.rangeStart, it.rangeEnd, it.bytesDone, it.status) }
                PlanCodec.progressChanges(stored, doneByChunk).forEach {
                    parts.setProgress(it.id, it.bytesDone, it.status, attempts[it.id] ?: 0)
                }
                tracks.setBytesDone(track.id, totalDone)
            }
            repo.updateProgress(id, totalDone, null)
        }
    }

    override suspend fun loadResume(id: Long): ResumeState? = db.withTransaction {
        val task = tasks.get(id) ?: return@withTransaction null
        val track = tracks.getByTask(id).firstOrNull() ?: return@withTransaction null
        val stored = parts.getByTrack(track.id).map {
            StoredPart(it.id, it.partIndex, it.rangeStart, it.rangeEnd, it.bytesDone, it.status)
        }
        PlanCodec.resumeOf(task.supportsResume, task.bytesTotal, task.etag, stored).also {
            Log.i(TAG, "loadResume: #$id ${if (it == null) "tidak bisa dilanjutkan" else "${it.chunks.size} potongan"}")
        }
    }

    private companion object {
        const val TAG = "RoomTaskStore"
    }
}
