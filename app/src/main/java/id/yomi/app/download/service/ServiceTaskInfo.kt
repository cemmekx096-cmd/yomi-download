// app/src/main/java/id/yomi/app/download/service/ServiceTaskInfo.kt
package id.yomi.app.download.service

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind

/**
 * Potret kecil satu tugas untuk layanan latar belakang: hanya yang dibutuhkan untuk memutuskan
 * "layanan perlu jalan atau tidak" dan menyusun teks notifikasi. Dipisah dari entity database supaya
 * logika notifikasi bisa dites tanpa Android.
 */
data class ServiceTaskInfo(
    val id: Long,
    /** Contoh "Judul Anime - E01". */
    val title: String,
    val status: DownloadStatus,
    val bytesDone: Long,
    val bytesTotal: Long?,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
    /** Fase tugas multi-track ("Audio", "Subtitle", "Video"); null bila tidak ada. */
    val phase: String?,
    /** Jenis track yang ditanyakan ke pengguna; hanya terisi saat tugas dijeda menunggu pilihan. */
    val pendingKind: TrackKind?,
    val errorMessage: String?,
)

/** Mengubah task database dan keadaan hidup menjadi [ServiceTaskInfo]. Murni dan teruji. */
object ServiceTaskInfos {

    /**
     * Null untuk tugas yang tidak relevan bagi notifikasi: sudah selesai atau dibatalkan.
     * Angka hidup ([live]) hanya dipakai saat RUNNING; selain itu memakai angka database.
     */
    fun from(task: DownloadTaskEntity, live: LiveSnapshot?): ServiceTaskInfo? {
        if (task.status == DownloadStatus.COMPLETED || task.status == DownloadStatus.CANCELED) return null
        val useLive = task.status == DownloadStatus.RUNNING && live != null
        return ServiceTaskInfo(
            id = task.id,
            title = listOf(task.seriesTitle, task.episodeLabel).filter { it.isNotBlank() }.joinToString(" - "),
            status = task.status,
            bytesDone = if (useLive) live!!.bytesDone else task.bytesDone,
            bytesTotal = if (useLive) live!!.bytesTotal else task.bytesTotal,
            speedBytesPerSec = if (useLive) live!!.speedBytesPerSec else 0L,
            etaSeconds = if (useLive) live!!.etaSeconds else null,
            phase = if (useLive) live!!.phase else null,
            pendingKind = if (task.status == DownloadStatus.PAUSED) task.pendingDecisionKind() else null,
            errorMessage = task.errorMessage,
        )
    }

    /** Mengubah seluruh daftar sekaligus; tugas yang tidak relevan dibuang. */
    fun fromAll(tasks: List<DownloadTaskEntity>, live: (Long) -> LiveSnapshot?): List<ServiceTaskInfo> =
        tasks.mapNotNull { from(it, live(it.id)) }
}
