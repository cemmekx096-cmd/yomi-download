// app/src/main/java/id/yomi/app/download/http/RangeDownloadModels.kt
package id.yomi.app.download.http

import id.yomi.app.download.chunk.ChunkPlanner
import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.retry.DownloadError
import java.io.File

/** Keadaan tersimpan untuk melanjutkan unduhan: rencana potongan dan byte yang sudah tertulis tiap potongan. */
data class ResumeState(
    val totalBytes: Long,
    /** ETag atau Last-Modified saat unduhan dimulai. */
    val validator: String?,
    val chunks: List<ChunkRange>,
    val doneByChunk: Map<Int, Long>,
)

/**
 * Rencana yang dipakai unduhan ini. Dilaporkan sekali di awal lewat [RangeDownloadListener.onPlan];
 * penyimpan state harus mengganti rencana lamanya dengan ini (rencana bisa berbeda dari resume bila
 * file di server berubah). [chunks] kosong bila ukuran tidak diketahui.
 */
data class DownloadPlan(
    val totalBytes: Long?,
    val validator: String?,
    val supportsRange: Boolean,
    val chunks: List<ChunkRange>,
)

data class RangeDownloadParams(
    val link: LinkHolder,
    /** File sementara tujuan tulis. */
    val target: File,
    val maxConnections: Int = 4,
    val minChunkBytes: Long = ChunkPlanner.DEFAULT_MIN_CHUNK_BYTES,
    val resume: ResumeState? = null,
    /**
     * Dipanggil sekali setelah ukuran diketahui, dengan sisa byte yang harus diunduh. Mengembalikan pesan
     * bila ruang tidak cukup: unduhan dijeda sebelum menulis apa pun. null berarti lanjut.
     */
    val spaceCheck: (remainingBytes: Long) -> String? = { null },
)

sealed interface RangeResult {
    data class Completed(val totalBytes: Long) : RangeResult

    /** Perlu jeda (mis. ruang habis). Bukan kegagalan; pengguna bisa melanjutkan nanti. */
    data class Paused(val reason: String) : RangeResult

    data class Failed(val error: DownloadError, val message: String) : RangeResult
}

/** Pemberitahuan dari pengunduh. Dipanggil dari thread pekerja, jadi implementasi harus cepat dan aman thread. */
interface RangeDownloadListener {
    fun onPlan(plan: DownloadPlan) {}

    /** [doneByChunk] adalah byte tertulis per potongan. Sudah dibatasi frekuensinya oleh pengunduh. */
    fun onProgress(totalDone: Long, doneByChunk: Map<Int, Long>) {}

    /** Satu kegagalan akan diulang setelah [delayMs]. */
    fun onRetry(error: DownloadError, attempt: Int, delayMs: Long) {}
}
