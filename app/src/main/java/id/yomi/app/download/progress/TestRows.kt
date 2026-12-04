// app/src/main/java/id/yomi/app/download/progress/TestRows.kt
package id.yomi.app.download.progress

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.repository.TaskMappers

/** Satu baris di layar uji unduhan, semua teks sudah siap ditampilkan. */
data class TestRow(
    val id: Long,
    val title: String,
    val statusText: String,
    val status: DownloadStatus,
    /** 0..100 */
    val percent: Int,
    /** True bila belum ada total sehingga bar tidak bisa menunjukkan persen. */
    val indeterminate: Boolean,
    val progressText: String,
    val speedText: String,
    val etaText: String,
    val error: String?,
    /** Lokasi file hasil, hanya saat selesai. */
    val savedTo: String?,
    val canPause: Boolean,
    val canResume: Boolean,
    val canRetry: Boolean,
    val canCancel: Boolean,
)

/** Mengubah task database dan keadaan hidup menjadi [TestRow]. Murni dan teruji. */
object TestRows {

    fun statusText(status: DownloadStatus): String? = when (status) {
        DownloadStatus.QUEUED -> "Antre"
        DownloadStatus.RUNNING -> "Mengunduh"
        DownloadStatus.MERGING -> "Menggabungkan"
        DownloadStatus.PAUSED -> "Dijeda"
        DownloadStatus.COMPLETED -> "Selesai"
        DownloadStatus.FAILED -> "Gagal"
        DownloadStatus.CANCELED -> null
    }

    /**
     * Null untuk task CANCELED. Saat RUNNING memakai [live] bila ada (lebih segar dan memuat total
     * perkiraan HLS), selain itu memakai angka di database. Kecepatan dan sisa waktu hanya tampil saat RUNNING.
     */
    fun build(task: DownloadTaskEntity, live: LiveSnapshot?): TestRow? {
        val statusText = statusText(task.status) ?: return null
        val running = task.status == DownloadStatus.RUNNING
        val useLive = running && live != null
        val done = if (useLive) live!!.bytesDone else task.bytesDone
        val total = if (useLive) live!!.bytesTotal else task.bytesTotal
        val completed = task.status == DownloadStatus.COMPLETED
        val percent = if (completed) 100 else TaskMappers.percentOf(done, total)
        val title = listOf(task.seriesTitle, task.episodeLabel).filter { it.isNotBlank() }.joinToString(" - ")
        return TestRow(
            id = task.id,
            title = title,
            statusText = statusText,
            status = task.status,
            percent = percent,
            indeterminate = running && (total == null || total <= 0L),
            progressText = DownloadFormat.progress(if (completed) (task.bytesTotal ?: done) else done, if (completed) (task.bytesTotal ?: done) else total),
            speedText = if (running) DownloadFormat.speed(live?.speedBytesPerSec ?: 0L) else "",
            etaText = if (running) DownloadFormat.eta(live?.etaSeconds) else "",
            error = if (task.status == DownloadStatus.FAILED) task.errorMessage ?: "Gagal tanpa pesan" else null,
            savedTo = if (completed) task.finalUri else null,
            canPause = task.status == DownloadStatus.QUEUED || running,
            canResume = task.status == DownloadStatus.PAUSED,
            canRetry = task.status == DownloadStatus.FAILED,
            canCancel = task.status != DownloadStatus.COMPLETED,
        )
    }
}
