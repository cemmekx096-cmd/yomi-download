// app/src/main/java/id/yomi/app/download/service/ProgressNotice.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.progress.DownloadFormat

/** Isi notifikasi layanan (yang menempel selama unduhan berjalan). Semua teks siap tampil. */
data class ProgressNotice(
    val title: String,
    val text: String,
    /** 0..100, hanya berarti bila [indeterminate] false. */
    val percent: Int,
    val indeterminate: Boolean,
    /** Tombol "Jeda semua" perlu tampil. */
    val canPauseAll: Boolean,
    /** Tombol "Lanjut semua" perlu tampil (ada tugas dijeda yang tidak menunggu pilihan). */
    val canResumeAll: Boolean,
)

/**
 * Menyusun notifikasi layanan dari daftar tugas. Selalu menghasilkan isi, karena layanan
 * foreground wajib punya notifikasi bahkan saat sedang menunggu waktu henti. Murni dan teruji.
 */
object ProgressNotices {

    const val APP_TITLE = "Yomi"

    fun build(tasks: List<ServiceTaskInfo>): ProgressNotice {
        val active = tasks.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.MERGING }
        val queued = tasks.count { it.status == DownloadStatus.QUEUED }
        val waiting = tasks.count { it.status == DownloadStatus.PAUSED && it.pendingKind != null }
        val resumable = tasks.count { it.status == DownloadStatus.PAUSED && it.pendingKind == null }
        val canPauseAll = active.isNotEmpty() || queued > 0
        val tail = tailText(queued, waiting)

        if (active.isEmpty()) {
            val head = if (queued > 0) "Menyiapkan unduhan" else "Tidak ada unduhan berjalan"
            return ProgressNotice(
                title = APP_TITLE,
                text = join(head, tail.takeIf { queued == 0 }),
                percent = 0,
                indeterminate = queued > 0,
                canPauseAll = canPauseAll,
                canResumeAll = resumable > 0,
            )
        }

        val (percent, indeterminate) = aggregate(active)
        val title: String
        val body: String
        if (active.size == 1) {
            val t = active.first()
            title = t.title.ifBlank { APP_TITLE }
            body = if (t.status == DownloadStatus.MERGING) {
                "Menggabungkan file…"
            } else {
                join(
                    t.phase,
                    if (indeterminate) null else "$percent%",
                    t.speedBytesPerSec.takeIf { it > 0L }?.let { DownloadFormat.speed(it) },
                    t.etaSeconds?.let { "sisa ${DownloadFormat.eta(it)}" },
                )
            }
        } else {
            title = "Mengunduh ${active.size} unduhan"
            val speed = active.sumOf { it.speedBytesPerSec }
            body = join(
                if (indeterminate) null else "$percent%",
                speed.takeIf { it > 0L }?.let { DownloadFormat.speed(it) },
            )
        }
        return ProgressNotice(
            title = title,
            text = join(body.ifBlank { "Mengunduh…" }, tail),
            percent = percent,
            indeterminate = indeterminate,
            canPauseAll = canPauseAll,
            canResumeAll = resumable > 0,
        )
    }

    /**
     * Persen gabungan atas tugas RUNNING yang ukurannya diketahui. Tugas MERGING tidak ikut
     * dihitung. Tanpa satu pun ukuran yang diketahui, bar dibuat tak tentu.
     */
    private fun aggregate(active: List<ServiceTaskInfo>): Pair<Int, Boolean> {
        val known = active.filter { it.status == DownloadStatus.RUNNING && (it.bytesTotal ?: 0L) > 0L }
        if (known.isEmpty()) return 0 to true
        val total = known.sumOf { it.bytesTotal!! }
        val done = known.sumOf { it.bytesDone.coerceIn(0L, it.bytesTotal!!) }
        return (done * 100L / total).toInt().coerceIn(0, 100) to false
    }

    private fun tailText(queued: Int, waiting: Int): String? =
        join(
            queued.takeIf { it > 0 }?.let { "$it antre" },
            waiting.takeIf { it > 0 }?.let { "$it menunggu pilihanmu" },
        ).ifBlank { null }

    private fun join(vararg parts: String?): String = parts.filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
}
