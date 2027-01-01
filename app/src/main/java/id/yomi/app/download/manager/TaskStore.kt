// app/src/main/java/id/yomi/app/download/manager/TaskStore.kt
package id.yomi.app.download.manager

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.http.DownloadPlan
import id.yomi.app.download.http.ResumeState
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import java.io.File

/**
 * Semua yang dibutuhkan manager dan pelaksana unduhan dari penyimpanan task. Implementasi nyata
 * memakai Room (DownloadRepository dan DAO); tes memakai versi di memori. Dengan antarmuka ini
 * seluruh logika antrean bisa dites di JVM tanpa database.
 */
interface TaskStore {
    suspend fun get(id: Long): DownloadTaskEntity?

    /** Semua task yang belum COMPLETED atau CANCELED, untuk penjadwalan. */
    suspend fun schedulable(): List<SchedulableTask>

    /** Id task satu anime yang belum selesai. */
    suspend fun idsForSeries(seriesId: String): List<Long>

    /** Pindah status bila sah (aturan di DownloadStatus.canTransitionTo). True bila berhasil. */
    suspend fun transition(id: Long, to: DownloadStatus, error: String? = null): Boolean

    suspend fun markCompleted(id: Long, finalUri: String, sizeBytes: Long): Boolean

    /** Menyimpan peringatan yang tidak menggagalkan task (contoh: subtitle mati). Null menghapusnya. */
    suspend fun setWarning(id: Long, warning: String?)

    /** Menandai task menunggu keputusan pengguna soal track [kind] (AUDIO atau SUBTITLE); null = tidak menunggu. */
    suspend fun setPendingDecision(id: Long, kind: TrackKind?)

    /**
     * Membuang track tambahan [kind] dari task, mengosongkan keputusan menunggu, dan mencatat [warning]
     * bila track itu memang ada. True bila ada track yang dibuang. Status task tidak diubah.
     */
    suspend fun dropExtraTrack(id: Long, kind: TrackKind, warning: String): Boolean

    /** Menyimpan rencana potongan baru (menggantikan yang lama) beserta validator dan dukungan resume. */
    suspend fun savePlan(id: Long, plan: DownloadPlan)

    /** Menyimpan byte tertulis per potongan dan total di task. */
    suspend fun saveProgress(id: Long, doneByChunk: Map<Int, Long>, totalDone: Long)

    /** Keadaan untuk melanjutkan, atau null bila belum ada rencana tersimpan. */
    suspend fun loadResume(id: Long): ResumeState?

    /** Saat app dibuka: task RUNNING atau MERGING yang terputus kembali ke antrean. Mengembalikan jumlahnya. */
    suspend fun recoverInterrupted(): Int

    /** Menghapus task beserta bagiannya; mengembalikan task yang dihapus untuk membersihkan file. */
    suspend fun delete(id: Long): DownloadTaskEntity?

    suspend fun moveUp(id: Long)

    suspend fun moveDown(id: Long)
}

/** Operasi file yang dibutuhkan manager dan pelaksana. Implementasi nyata membungkus StorageManager. */
interface TaskFiles {
    /** File sementara tempat unduhan ditulis; folder induknya dibuat bila belum ada. */
    fun tempFile(task: DownloadTaskEntity): File

    /** Memindahkan file jadi ke folder judul. Mengembalikan file akhir (nama bisa berbeda bila bentrok). */
    fun finalize(task: DownloadTaskEntity, source: File): File

    fun deleteTemp(task: DownloadTaskEntity): Boolean

    /** Menghapus file hasil unduhan (finalUri). True bila sudah tidak ada. */
    fun deleteFinal(task: DownloadTaskEntity): Boolean

    /**
     * Ruang kosong (byte) yang bisa dipakai task ini: yang terkecil dari folder sementara dan folder tujuan.
     * Bawaan: tidak terbatas (untuk implementasi uji).
     */
    fun freeBytes(task: DownloadTaskEntity): Long = Long.MAX_VALUE
}

/** Menjalankan satu task sampai selesai, gagal, atau dijeda. Dibatalkan lewat pembatalan koroutine. */
interface TaskExecutor {
    /**
     * Dipanggil saat task sudah berstatus RUNNING. Pelaksana yang menulis status akhir (COMPLETED,
     * FAILED, atau PAUSED). Bila dibatalkan, status tidak diubah; manager yang menentukan.
     */
    suspend fun run(taskId: Long)
}
