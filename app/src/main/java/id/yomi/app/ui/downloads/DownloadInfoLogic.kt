// path: app/src/main/java/id/yomi/app/ui/downloads/DownloadInfoLogic.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.PartStateKind
import id.yomi.app.contract.SegmentProgress
import id.yomi.app.contract.SegmentSummary
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskState
import java.util.Locale

/** Aksi utama di lembar Info: Jeda, Lanjut, atau Coba lagi. Null bila tidak ada yang berlaku. */
enum class InfoAction { PAUSE, RESUME, RETRY }

fun infoPrimaryAction(status: DownloadStatus): InfoAction? = when (status) {
    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> InfoAction.PAUSE
    DownloadStatus.PAUSED -> InfoAction.RESUME
    DownloadStatus.FAILED -> InfoAction.RETRY
    DownloadStatus.MERGING, DownloadStatus.COMPLETED -> null
}

/** Satu baris koneksi (unduhan file utuh) atau segmen yang sedang diunduh (HLS) di lembar Info. */
data class PartRow(
    /** "01" untuk koneksi, "043" untuk segmen (lebar mengikuti jumlah segmen). */
    val label: String,
    val state: PartStateKind,
    val percent: Int,
    /** Terisi untuk koneksi. Null untuk segmen (ukuran segmen tidak dilaporkan). */
    val bytesDone: Long?,
    val bytesTotal: Long?,
)

/** Satu petak di garis kecil di bawah bar progres: satu per koneksi atau per segmen yang aktif. */
data class StripCell(
    val state: PartStateKind,
    val percent: Int,
)

fun percentOf(done: Long, total: Long): Int =
    if (total <= 0L) 0 else (done * 100 / total).coerceIn(0L, 100L).toInt()

/** "5,98 MiB (8%)": byte terunduh dan persennya. */
fun downloadedSummary(task: TaskState, locale: Locale = Locale.getDefault()): String =
    "${formatFileSize(task.bytesDone, locale)} (${task.percent}%)"

/**
 * Segmen HLS yang sedang diunduh. Jumlahnya hanya sebanyak pengaturan segmen paralel (4 sampai 12),
 * bukan seluruh segmen. Bila engine tidak melaporkan persen ([SegmentSummary.active] kosong) tetapi
 * ada yang berjalan, dipakai perkiraan: segmen tepat setelah yang selesai, dengan persen 0.
 */
fun activeSegments(segments: SegmentSummary): List<SegmentProgress> =
    if (segments.active.isNotEmpty()) {
        segments.active.sortedBy { it.index }
    } else {
        List(segments.running.coerceAtLeast(0)) { SegmentProgress(index = segments.done + it, percent = 0) }
    }

/** Jumlah bagian yang tampil: segmen aktif (HLS) atau koneksi. */
fun partCount(detail: TaskDetail): Int =
    detail.segments?.let { activeSegments(it).size } ?: detail.connections.size

/** Jumlah bagian yang benar-benar sedang diunduh. */
fun activePartCount(detail: TaskDetail): Int =
    detail.segments?.let { activeSegments(it).size } ?: detail.connections.count { it.state == PartStateKind.RUNNING }

/**
 * Baris rincian di lembar Info: segmen yang sedang diunduh (HLS), atau semua koneksi (file utuh,
 * sebanyak pengaturan koneksi per file). Tidak pernah memuat ratusan segmen.
 */
fun partRows(detail: TaskDetail): List<PartRow> {
    val segments = detail.segments
    if (segments != null) {
        val width = segments.total.toString().length.coerceAtLeast(2)
        return activeSegments(segments).map { segment ->
            PartRow(
                label = (segment.index + 1).toString().padStart(width, '0'),
                state = PartStateKind.RUNNING,
                percent = segment.percent.coerceIn(0, 100),
                bytesDone = null,
                bytesTotal = null,
            )
        }
    }
    return detail.connections.map { connection ->
        PartRow(
            label = (connection.index + 1).toString().padStart(2, '0'),
            state = connection.state,
            percent = percentOf(connection.bytesDone, connection.bytesTotal),
            bytesDone = connection.bytesDone,
            bytesTotal = connection.bytesTotal,
        )
    }
}

/** Petak garis kecil, satu per baris rincian, masing-masing terisi sesuai persennya. */
fun stripCells(detail: TaskDetail): List<StripCell> = partRows(detail).map { StripCell(it.state, it.percent) }
