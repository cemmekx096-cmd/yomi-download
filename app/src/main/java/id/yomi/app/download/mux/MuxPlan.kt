// app/src/main/java/id/yomi/app/download/mux/MuxPlan.kt
package id.yomi.app.download.mux

import java.io.File

/**
 * Permintaan menggabung satu video dengan audio dan/atau subtitle menjadi satu file.
 *
 *  - [video]: file video hasil unduh (wajib).
 *  - [audio], [subtitle]: file pendamping bila ada.
 *  - [subtitleExtension]: ekstensi asli subtitle (srt, vtt, ass, ...), menentukan codec tujuan.
 *  - [output]: file tujuan sementara (di cacheDir); pemanggil yang menyalinnya ke folder judul.
 *  - [maxDurationSeconds]: batas durasi (pengaman, karena durasi hasil mengikuti stream terpanjang).
 */
data class MuxRequest(
    val video: File,
    val audio: File?,
    val subtitle: File?,
    val subtitleExtension: String,
    val output: File,
    val maxDurationSeconds: Double?,
)

sealed interface MuxResult {
    data object Done : MuxResult
    data class Failed(val message: String) : MuxResult
}

/** Penggabung track. Implementasi Android memakai ffmpeg; tes memakai tiruan. */
interface Muxer {
    suspend fun mux(request: MuxRequest): MuxResult
}
