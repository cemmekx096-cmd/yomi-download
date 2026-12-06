// app/src/main/java/id/yomi/app/download/service/AttentionNotice.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind

/** Aksi yang bisa dipasang pada tombol notifikasi. Penerjemahan ke perintah manager ada di lapisan Android. */
enum class NoticeActionType {
    /** Lanjut tanpa audio atau subtitle yang bermasalah. */
    SKIP_TRACK,

    /** Coba lagi / lanjutkan tugas yang dijeda. */
    RESUME,

    /** Coba ulang tugas yang gagal. */
    RETRY,
}

data class NoticeAction(val type: NoticeActionType, val label: String)

enum class AttentionKind { TRACK_QUESTION, FAILED }

/**
 * Notifikasi biasa (bukan notifikasi layanan) untuk tugas yang butuh perhatian pengguna: dijeda
 * menunggu pilihan soal audio atau subtitle, atau gagal. Satu tugas paling banyak satu notifikasi.
 */
data class AttentionNotice(
    val taskId: Long,
    val kind: AttentionKind,
    /** Berubah bila isi pentingnya berubah (mis. pertanyaan pindah dari audio ke subtitle) sehingga notifikasi dikirim ulang. */
    val key: String,
    val title: String,
    val text: String,
    val actions: List<NoticeAction>,
)

/** Menyusun daftar notifikasi perhatian dari daftar tugas. Murni dan teruji. */
object AttentionNotices {

    /** Id notifikasi layanan; id notifikasi perhatian dimulai dari [ATTENTION_ID_BASE] agar tidak bentrok. */
    const val PROGRESS_NOTIFICATION_ID = 1
    const val ATTENTION_ID_BASE = 1000

    /** Id notifikasi perhatian untuk tugas [taskId]; stabil, selalu di atas [ATTENTION_ID_BASE]. */
    fun notificationId(taskId: Long): Int = ATTENTION_ID_BASE + (taskId and 0xFFFFFL).toInt()

    fun build(tasks: List<ServiceTaskInfo>): List<AttentionNotice> = tasks.mapNotNull { buildOne(it) }

    private fun buildOne(task: ServiceTaskInfo): AttentionNotice? {
        val title = task.title.ifBlank { ProgressNotices.APP_TITLE }
        val pending = task.pendingKind
        return when {
            task.status == DownloadStatus.PAUSED && pending != null -> {
                val word = trackWord(pending)
                AttentionNotice(
                    taskId = task.id,
                    kind = AttentionKind.TRACK_QUESTION,
                    key = "${task.id}:Q:${pending.name}",
                    title = title,
                    text = task.errorMessage ?: "${word.replaceFirstChar { it.uppercase() }} bermasalah. Lanjutkan tanpa $word?",
                    actions = listOf(
                        NoticeAction(NoticeActionType.SKIP_TRACK, "Lanjut tanpa $word"),
                        NoticeAction(NoticeActionType.RESUME, "Coba lagi"),
                    ),
                )
            }
            task.status == DownloadStatus.FAILED -> AttentionNotice(
                taskId = task.id,
                kind = AttentionKind.FAILED,
                key = "${task.id}:F",
                title = title,
                text = task.errorMessage ?: "Gagal tanpa pesan",
                actions = listOf(NoticeAction(NoticeActionType.RETRY, "Coba lagi")),
            )
            else -> null
        }
    }

    private fun trackWord(kind: TrackKind): String = if (kind == TrackKind.AUDIO) "audio" else "subtitle"
}
