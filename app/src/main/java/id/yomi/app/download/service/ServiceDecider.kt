// app/src/main/java/id/yomi/app/download/service/ServiceDecider.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus

/**
 * Memutuskan kapan layanan latar belakang harus tetap berjalan (foreground) dan kapan boleh berhenti.
 *
 * Aturan:
 *  - Ada tugas QUEUED, RUNNING, atau MERGING: layanan jalan.
 *  - Hanya ada tugas dijeda, gagal, atau menunggu pilihan pengguna (atau tidak ada tugas): layanan
 *    boleh berhenti, tetapi baru setelah [graceMs] tanpa pekerjaan. Jeda ini mencegah layanan
 *    menyala-mati berulang saat tugas pindah dari satu ke yang lain, dan memberi waktu pada daftar
 *    tugas yang baru dibaca dari database.
 *  - Tugas yang dijeda menunggu pilihan TIDAK menahan layanan; pengingatnya adalah notifikasi biasa
 *    (lihat [AttentionNotices]), bukan notifikasi layanan.
 *
 * Menyimpan satu keadaan (sejak kapan menganggur), jadi satu instance dipakai satu layanan dan
 * dipanggil dari satu tempat. Waktu dikirim lewat parameter supaya mudah dites.
 */
class ServiceDecider(private val graceMs: Long = DEFAULT_GRACE_MS) {

    private var idleSinceMs: Long? = null

    /** True bila layanan harus tetap berjalan pada waktu [nowMs]. */
    @Synchronized
    fun shouldRun(tasks: List<ServiceTaskInfo>, nowMs: Long): Boolean {
        if (tasks.any { isBusy(it.status) }) {
            idleSinceMs = null
            return true
        }
        val since = idleSinceMs ?: nowMs.also { idleSinceMs = it }
        return nowMs - since < graceMs
    }

    /** Dipanggil saat layanan dimulai ulang supaya hitungan menganggur dimulai dari nol. */
    @Synchronized
    fun reset() {
        idleSinceMs = null
    }

    companion object {
        const val DEFAULT_GRACE_MS = 15_000L

        fun isBusy(status: DownloadStatus): Boolean =
            status == DownloadStatus.QUEUED || status == DownloadStatus.RUNNING || status == DownloadStatus.MERGING
    }
}
