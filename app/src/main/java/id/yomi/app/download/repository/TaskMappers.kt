// app/src/main/java/id/yomi/app/download/repository/TaskMappers.kt
package id.yomi.app.download.repository

import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.download.db.entity.DownloadTaskEntity
import java.util.Calendar
import java.util.TimeZone
import id.yomi.app.contract.DownloadStatus as UiStatus
import id.yomi.app.download.model.DownloadStatus as EngineStatus

/**
 * Pengubah entity database menjadi model kontrak yang dibaca UI. Murni (tanpa Android, tanpa Room)
 * dan teruji. Kecepatan dan sisa waktu tidak disimpan di database; manajer memberikannya dari
 * SpeedMeter saat memanggil [toTaskState].
 */
object TaskMappers {

    /** Status internal ke status kontrak. CANCELED tidak ada di kontrak (batal = baris dihapus), hasilnya null. */
    fun uiStatus(status: EngineStatus): UiStatus? = when (status) {
        EngineStatus.QUEUED -> UiStatus.QUEUED
        EngineStatus.RUNNING -> UiStatus.RUNNING
        EngineStatus.MERGING -> UiStatus.MERGING
        EngineStatus.PAUSED -> UiStatus.PAUSED
        EngineStatus.COMPLETED -> UiStatus.COMPLETED
        EngineStatus.FAILED -> UiStatus.FAILED
        EngineStatus.CANCELED -> null
    }

    /** Ikon unduh per episode di halaman anime. */
    fun episodeState(status: EngineStatus): EpisodeDownloadState = when (status) {
        EngineStatus.QUEUED -> EpisodeDownloadState.QUEUED
        EngineStatus.RUNNING -> EpisodeDownloadState.DOWNLOADING
        EngineStatus.MERGING -> EpisodeDownloadState.MERGING
        EngineStatus.PAUSED -> EpisodeDownloadState.PAUSED
        EngineStatus.COMPLETED -> EpisodeDownloadState.COMPLETED
        EngineStatus.FAILED -> EpisodeDownloadState.FAILED
        EngineStatus.CANCELED -> EpisodeDownloadState.NONE
    }

    /** Persen 0..100 (dibulatkan ke bawah). Total tidak diketahui atau nol berarti 0. */
    fun percentOf(done: Long, total: Long?): Int {
        if (total == null || total <= 0L || done <= 0L) return 0
        val percent = done.coerceAtMost(total) * 100L / total
        return percent.toInt()
    }

    /**
     * Satu task per episode: yang terbaru (id terbesar) menang, task CANCELED diabaikan.
     * Kunci hasilnya adalah nilai EpisodeId. Dipakai mengisi Episode.downloadState.
     */
    fun latestPerEpisode(tasks: List<DownloadTaskEntity>): Map<String, DownloadTaskEntity> =
        tasks
            .filter { it.status != EngineStatus.CANCELED }
            .groupBy { it.episodeId }
            .mapValues { (_, list) -> list.maxByOrNull { it.id }!! }

    /** Nomor urut tampilan (mulai 1) menurut queueOrder lalu id. Kuncinya id task. */
    fun queuePositions(tasks: List<DownloadTaskEntity>): Map<Long, Int> =
        tasks
            .sortedWith(compareBy<DownloadTaskEntity> { it.queueOrder }.thenBy { it.id })
            .mapIndexed { index, task -> task.id to index + 1 }
            .toMap()

    /**
     * Satu baris tab Antrean. Null untuk task CANCELED. Kecepatan dan sisa waktu hanya berarti saat
     * RUNNING, selain itu dipaksa 0 dan null. [percent] diisi bila persen dihitung dari bagian (HLS).
     */
    fun toTaskState(
        task: DownloadTaskEntity,
        queuePosition: Int,
        speedBytesPerSec: Long = 0L,
        etaSeconds: Long? = null,
        percent: Int? = null,
    ): TaskState? {
        val status = uiStatus(task.status) ?: return null
        val running = task.status == EngineStatus.RUNNING
        return TaskState(
            id = TaskId(task.id.toString()),
            episodeId = EpisodeId(task.episodeId),
            seriesId = SeriesId(task.seriesId),
            seriesTitle = task.seriesTitle,
            episodeLabel = task.episodeLabel,
            status = status,
            percent = percent ?: if (task.status == EngineStatus.COMPLETED) 100 else percentOf(task.bytesDone, task.bytesTotal),
            bytesDone = task.bytesDone,
            bytesTotal = task.bytesTotal,
            speedBytesPerSec = if (running) speedBytesPerSec.coerceAtLeast(0L) else 0L,
            etaSeconds = if (running) etaSeconds else null,
            queuePosition = queuePosition,
            error = if (task.status == EngineStatus.FAILED) task.errorMessage else null,
            linkExpiresAtMillis = task.linkExpiresAtMillis,
            providerName = task.providerName,
        )
    }

    /** Satu baris tab Selesai. Null bila task belum COMPLETED. [fileExists] diperiksa pemanggil di penyimpanan. */
    fun toCompleted(task: DownloadTaskEntity, fileExists: Boolean): CompletedDownload? {
        if (task.status != EngineStatus.COMPLETED) return null
        return CompletedDownload(
            taskId = TaskId(task.id.toString()),
            episodeId = EpisodeId(task.episodeId),
            seriesId = SeriesId(task.seriesId),
            seriesTitle = task.seriesTitle,
            episodeLabel = task.episodeLabel,
            sizeBytes = task.bytesTotal ?: task.bytesDone,
            format = task.outputExtension,
            sourceName = task.sourceName,
            completedAtMillis = task.completedAtMillis ?: task.updatedAtMillis,
            fileExists = fileExists,
            fileUri = task.finalUri,
        )
    }

    /** Awal hari (00:00:00.000) menurut zona waktu yang diberikan, dalam epoch millis. */
    fun dayStartMillis(millis: Long, timeZone: TimeZone): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = millis
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    /** Kelompok per hari, hari terbaru dulu, dan terbaru dulu di dalam hari (tab Selesai). */
    fun groupCompletedByDay(items: List<CompletedDownload>, timeZone: TimeZone): List<DatedGroup<CompletedDownload>> =
        items
            .sortedByDescending { it.completedAtMillis }
            .groupBy { dayStartMillis(it.completedAtMillis, timeZone) }
            .map { (dayStart, list) -> DatedGroup(dayStart, list) }
}
