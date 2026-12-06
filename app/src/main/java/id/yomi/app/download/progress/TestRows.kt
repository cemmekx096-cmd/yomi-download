// app/src/main/java/id/yomi/app/download/progress/TestRows.kt
package id.yomi.app.download.progress

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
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
    /** Fase tugas multi-track yang sedang berjalan ("Audio", "Subtitle", "Video"), null bila tidak ada. */
    val phase: String?,
    /** Peringatan yang tidak menggagalkan tugas (contoh "Audio dilewati atas pilihanmu."). */
    val warning: String?,
    /** Pertanyaan bila tugas dijeda menunggu pilihan soal audio atau subtitle; null bila tidak. */
    val question: String?,
    /** Teks tombol "Lanjut tanpa …" bila [question] ada. */
    val skipLabel: String?,
    /** "Coba lagi" bila menunggu pilihan, selain itu "Lanjut". */
    val resumeLabel: String,
    /** Alasan jeda selain pertanyaan (contoh ruang habis). */
    val pauseNote: String?,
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

    private fun trackLabel(kind: TrackKind): String = if (kind == TrackKind.AUDIO) "Audio" else "Subtitle"

    /**
     * Null untuk task CANCELED. Saat RUNNING memakai [live] bila ada (lebih segar dan memuat total
     * perkiraan HLS), selain itu memakai angka di database. Kecepatan dan sisa waktu hanya tampil saat RUNNING.
     */
    fun build(task: DownloadTaskEntity, live: LiveSnapshot?): TestRow? {
        val baseStatus = statusText(task.status) ?: return null
        val running = task.status == DownloadStatus.RUNNING
        val pendingKind = if (task.status == DownloadStatus.PAUSED) task.pendingDecisionKind() else null
        val phase = if (running) live?.phase else null
        val statusText = when {
            pendingKind != null -> "Menunggu pilihanmu"
            phase != null -> "$baseStatus · $phase"
            else -> baseStatus
        }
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
            phase = phase,
            warning = task.warningMessage,
            question = pendingKind?.let { task.errorMessage ?: "${trackLabel(it)} bermasalah. Lanjutkan tanpa ${trackLabel(it).lowercase()}?" },
            skipLabel = pendingKind?.let { "Lanjut tanpa ${trackLabel(it).lowercase()}" },
            resumeLabel = if (pendingKind != null) "Coba lagi" else "Lanjut",
            pauseNote = if (task.status == DownloadStatus.PAUSED && pendingKind == null) task.errorMessage else null,
            savedTo = if (completed) task.finalUri else null,
            canPause = task.status == DownloadStatus.QUEUED || running,
            canResume = task.status == DownloadStatus.PAUSED,
            canRetry = task.status == DownloadStatus.FAILED,
            canCancel = task.status != DownloadStatus.COMPLETED,
        )
    }
}
