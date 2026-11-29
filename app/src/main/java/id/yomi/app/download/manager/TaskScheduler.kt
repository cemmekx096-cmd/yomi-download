// app/src/main/java/id/yomi/app/download/manager/TaskScheduler.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus

/** Potret minimal satu task untuk keperluan penjadwalan. */
data class SchedulableTask(
    val id: Long,
    val status: DownloadStatus,
    val queueOrder: Long,
)

/**
 * Memilih task mana yang harus dimulai sekarang ("unduhan bersama").
 *
 * Fungsi murni: tidak menyimpan state dan tidak menyentuh database atau jaringan. Pemanggil
 * (DownloadTaskManager) memanggilnya tiap kali ada yang berubah: task baru, task selesai, dijeda,
 * gagal, di-resume, urutan berubah, atau batas unduhan bersamaan diubah.
 *
 * Aturan:
 * - Slot dihitung dari task RUNNING saja. MERGING tidak menahan slot (terikat disk, bukan jaringan).
 * - Hanya task QUEUED yang bisa dimulai. PAUSED, FAILED, CANCELED, dan COMPLETED dilewati, jadi
 *   task yang dijeda atau gagal tidak menghalangi task berikutnya.
 * - Urutan memakai queueOrder terkecil lebih dulu, lalu id terkecil bila sama.
 * - Tidak ada preemption: bila batas diturunkan di bawah jumlah task berjalan, tidak ada yang dihentikan.
 */
object TaskScheduler {

    fun pickToStart(tasks: List<SchedulableTask>, maxConcurrent: Int): List<Long> {
        require(maxConcurrent >= 1) { "maxConcurrent harus >= 1, dapat $maxConcurrent" }
        val running = tasks.count { it.status == DownloadStatus.RUNNING }
        val freeSlots = maxConcurrent - running
        if (freeSlots <= 0) return emptyList()
        return tasks
            .filter { it.status == DownloadStatus.QUEUED }
            .sortedWith(compareBy<SchedulableTask> { it.queueOrder }.thenBy { it.id })
            .take(freeSlots)
            .map { it.id }
    }
}
