// app/src/test/java/id/yomi/app/download/testutil/InMemoryTaskStore.kt
package id.yomi.app.download.testutil

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.http.ResumeState
import id.yomi.app.download.manager.OrderedItem
import id.yomi.app.download.manager.QueueOrder
import id.yomi.app.download.manager.SchedulableTask
import id.yomi.app.download.manager.TaskFiles
import id.yomi.app.download.manager.TaskStore
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** TaskStore di memori untuk tes. Aturan status sama dengan yang nyata (canTransitionTo). */
class InMemoryTaskStore : TaskStore {
    private val lock = Any()
    private val tasks = LinkedHashMap<Long, DownloadTaskEntity>()
    private var nextId = 1L
    private var nextOrder = 1L

    val plans = HashMap<Long, DownloadPlan>()
    val progress = HashMap<Long, Pair<Map<Int, Long>, Long>>()
    val transitions = CopyOnWriteArrayList<Triple<Long, DownloadStatus, String?>>()

    /** Menambah task QUEUED (atau status lain) dan mengembalikan id-nya. */
    fun add(
        seriesId: String = "s1",
        status: DownloadStatus = DownloadStatus.QUEUED,
        type: DownloadType = DownloadType.HTTP_RANGE,
        mediaUrl: String = "https://a.com/v.mp4",
        finalUri: String? = null,
        extraTracks: String = "",
    ): Long = synchronized(lock) {
        val id = nextId++
        tasks[id] = DownloadTaskEntity(
            id = id, episodeId = "e$id", seriesId = seriesId, seriesTitle = "Judul", episodeLabel = "E$id",
            type = type, mediaUrl = mediaUrl, status = status, queueOrder = nextOrder++,
            seriesFolder = "Judul", fileName = "Judul - E$id.mp4", tempDir = "tmp/$id", outputExtension = "mp4",
            finalUri = finalUri, extraTracks = extraTracks, createdAtMillis = 0, updatedAtMillis = 0,
        )
        id
    }

    fun statusOf(id: Long): DownloadStatus? = synchronized(lock) { tasks[id]?.status }
    fun pendingOf(id: Long): TrackKind? = synchronized(lock) { tasks[id]?.pendingDecisionKind() }
    fun extraOf(id: Long): String? = synchronized(lock) { tasks[id]?.extraTracks }
    fun warningOf(id: Long): String? = synchronized(lock) { tasks[id]?.warningMessage }
    fun errorOf(id: Long): String? = synchronized(lock) { tasks[id]?.errorMessage }
    fun ids(): List<Long> = synchronized(lock) { tasks.keys.toList() }

    override suspend fun get(id: Long) = synchronized(lock) { tasks[id] }

    override suspend fun schedulable() = synchronized(lock) {
        tasks.values
            .filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.CANCELED }
            .map { SchedulableTask(it.id, it.status, it.queueOrder) }
    }

    override suspend fun idsForSeries(seriesId: String) = synchronized(lock) {
        tasks.values.filter { it.seriesId == seriesId && it.status != DownloadStatus.COMPLETED }.map { it.id }
    }

    override suspend fun transition(id: Long, to: DownloadStatus, error: String?): Boolean = synchronized(lock) {
        val current = tasks[id] ?: return false
        if (!current.status.canTransitionTo(to)) return false
        tasks[id] = current.copy(status = to, errorMessage = error)
        transitions += Triple(id, to, error)
        true
    }

    override suspend fun markCompleted(id: Long, finalUri: String, sizeBytes: Long): Boolean = synchronized(lock) {
        val current = tasks[id] ?: return false
        if (!current.status.canTransitionTo(DownloadStatus.COMPLETED)) return false
        tasks[id] = current.copy(status = DownloadStatus.COMPLETED, finalUri = finalUri, bytesDone = sizeBytes, bytesTotal = sizeBytes)
        transitions += Triple(id, DownloadStatus.COMPLETED, null)
        true
    }

    override suspend fun setWarning(id: Long, warning: String?) {
        synchronized(lock) { tasks[id]?.let { tasks[id] = it.copy(warningMessage = warning) } }
    }

    override suspend fun setPendingDecision(id: Long, kind: TrackKind?) {
        synchronized(lock) { tasks[id]?.let { tasks[id] = it.copy(pendingDecision = kind?.name) } }
    }

    override suspend fun dropExtraTrack(id: Long, kind: TrackKind, warning: String): Boolean = synchronized(lock) {
        val current = tasks[id] ?: return false
        tasks[id] = current.withoutExtraTrack(kind, warning, 0L)
        current.extraTrackList().any { it.kind == kind }
    }

    override suspend fun savePlan(id: Long, plan: DownloadPlan) {
        synchronized(lock) {
            plans[id] = plan
            progress.remove(id)
            tasks[id]?.let { tasks[id] = it.copy(supportsResume = plan.supportsRange, bytesTotal = plan.totalBytes, etag = plan.validator) }
        }
    }

    override suspend fun saveProgress(id: Long, doneByChunk: Map<Int, Long>, totalDone: Long) {
        synchronized(lock) {
            progress[id] = doneByChunk to totalDone
            tasks[id]?.let { tasks[id] = it.copy(bytesDone = totalDone) }
        }
    }

    override suspend fun loadResume(id: Long): ResumeState? = synchronized(lock) {
        val plan = plans[id] ?: return null
        val total = plan.totalBytes ?: return null
        if (plan.chunks.isEmpty()) return null
        ResumeState(total, plan.validator, plan.chunks, progress[id]?.first ?: emptyMap())
    }

    override suspend fun recoverInterrupted(): Int = synchronized(lock) {
        var n = 0
        for ((id, t) in tasks.entries.toList()) {
            if (t.status == DownloadStatus.RUNNING || t.status == DownloadStatus.MERGING) {
                tasks[id] = t.copy(status = DownloadStatus.QUEUED); n++
            }
        }
        n
    }

    override suspend fun delete(id: Long): DownloadTaskEntity? = synchronized(lock) { tasks.remove(id) }

    override suspend fun moveUp(id: Long) = reorder(id, QueueOrder::moveUp)
    override suspend fun moveDown(id: Long) = reorder(id, QueueOrder::moveDown)

    private fun reorder(id: Long, compute: (List<OrderedItem>, Long) -> List<id.yomi.app.download.manager.OrderChange>) {
        synchronized(lock) {
            val changes = compute(tasks.values.map { OrderedItem(it.id, it.queueOrder) }, id)
            changes.forEach { c -> tasks[c.id]?.let { tasks[c.id] = it.copy(queueOrder = c.newOrder) } }
        }
    }
}

/** TaskFiles untuk tes: file sungguhan di folder sementara yang diberikan. */
class FakeTaskFiles(private val root: File) : TaskFiles {
    /** Ruang kosong yang dilaporkan; bisa diubah tes. */
    @Volatile var free: Long = Long.MAX_VALUE
    override fun freeBytes(task: DownloadTaskEntity): Long = free

    val deletedTemp = CopyOnWriteArrayList<Long>()
    val deletedFinal = CopyOnWriteArrayList<Long>()

    override fun tempFile(task: DownloadTaskEntity): File {
        val dir = File(root, "tmp/${task.id}")
        dir.mkdirs()
        return File(dir, "media.part")
    }

    override fun finalize(task: DownloadTaskEntity, source: File): File {
        val dir = File(root, "download/${task.seriesFolder}")
        dir.mkdirs()
        val target = File(dir, task.fileName)
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
        return target
    }

    override fun deleteTemp(task: DownloadTaskEntity): Boolean {
        deletedTemp += task.id
        return File(root, "tmp/${task.id}").deleteRecursively()
    }

    override fun deleteFinal(task: DownloadTaskEntity): Boolean {
        deletedFinal += task.id
        return task.finalUri?.let { File(it).delete() } ?: true
    }
}
