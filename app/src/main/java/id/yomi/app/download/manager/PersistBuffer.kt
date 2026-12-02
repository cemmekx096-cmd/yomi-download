// app/src/main/java/id/yomi/app/download/manager/PersistBuffer.kt
package id.yomi.app.download.manager

import id.yomi.app.download.http.DownloadPlan

/**
 * Perantara antara pengunduh (yang melapor dari banyak thread, tanpa suspend) dan penyimpanan (yang
 * suspend dan lambat). Pengunduh menaruh keadaan terbaru di sini; satu penulis mengambilnya berkala.
 * Hanya keadaan terbaru yang disimpan: laporan progres yang terlewat tidak apa-apa, tetapi rencana
 * baru selalu mendahului progres, dan progres milik rencana lama dibuang.
 */
internal class PersistBuffer {

    data class Progress(val total: Long, val byChunk: Map<Int, Long>)

    data class Snapshot(val plan: DownloadPlan?, val progress: Progress?) {
        val isEmpty: Boolean get() = plan == null && progress == null
    }

    private var plan: DownloadPlan? = null
    private var progress: Progress? = null

    @Synchronized
    fun plan(newPlan: DownloadPlan) {
        plan = newPlan
        progress = null
    }

    @Synchronized
    fun progress(total: Long, byChunk: Map<Int, Long>) {
        progress = Progress(total, byChunk)
    }

    /** Mengambil dan mengosongkan isi buffer. */
    @Synchronized
    fun take(): Snapshot {
        val snapshot = Snapshot(plan, progress)
        plan = null
        progress = null
        return snapshot
    }
}
