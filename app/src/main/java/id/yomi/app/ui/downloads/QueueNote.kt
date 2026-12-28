// path: app/src/main/java/id/yomi/app/ui/downloads/QueueNote.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.TaskState

/**
 * Keterangan satu baris di tab Antrean, di luar kasus gagal (punya tombol Ulangi sendiri) dan
 * jeda menunggu keputusan audio/subtitle (punya tombol Lanjut tanpa sendiri). Murni, tanpa Android.
 *
 * Contoh: tugas dijeda karena ruang penyimpanan habis, atau antre karena "Hanya Wi-Fi" menunggu Wi-Fi.
 */
fun queueNoteOf(task: TaskState): String? {
    val text = task.error?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (task.status) {
        DownloadStatus.PAUSED -> if (task.skipLabel == null) text else null
        DownloadStatus.QUEUED -> text
        else -> null
    }
}
