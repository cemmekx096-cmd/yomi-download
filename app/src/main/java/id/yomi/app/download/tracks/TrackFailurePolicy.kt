// app/src/main/java/id/yomi/app/download/tracks/TrackFailurePolicy.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind

/** Apa yang dilakukan pada seluruh tugas ketika satu track gagal (setelah semua percobaan ulang habis). */
enum class TrackOutcome {
    /**
     * Tugas dijeda dan pengguna ditanya apakah lanjut tanpa track itu. Pilihannya: lanjut tanpa
     * track tersebut, atau coba lagi (melanjutkan tugas seperti biasa).
     */
    ASK_USER,

    /** Seluruh tugas gagal dengan pesan jelas. */
    FAIL_TASK,

    /** Seluruh tugas dijeda (masalah ada di perangkat, bukan di link), bisa dilanjutkan. */
    PAUSE_TASK,
}

/**
 * Aturan kegagalan per jenis track (keputusan pemilik proyek):
 *  - Audio atau subtitle bermasalah (link mati, ditolak, koneksi gagal): tugas dijeda dan pengguna
 *    ditanya apakah lanjut tanpa track itu. Tugas yang berjalan di latar belakang tetap dijeda sampai
 *    pengguna memilih; antrean lain jalan terus.
 *  - Video gagal: tugas gagal (tanpa video tidak ada yang berguna).
 *  - Ruang habis: tugas dijeda, apa pun jenis track-nya.
 *  - Dibatalkan: tidak pernah ditanyakan.
 * Masalah mixing atau format (penggabungan ke file video) bukan kegagalan unduh dan diputuskan
 * terpisah di tahap Muxer: audio gagal tetapi mux berhasil berarti tugas selesai dengan peringatan.
 * Murni, tanpa Android.
 */
object TrackFailurePolicy {

    fun decide(kind: TrackKind, error: ErrorKind): TrackOutcome = when {
        error == ErrorKind.DISK_FULL -> TrackOutcome.PAUSE_TASK
        error == ErrorKind.CANCELLED -> TrackOutcome.FAIL_TASK
        kind == TrackKind.VIDEO -> TrackOutcome.FAIL_TASK
        else -> TrackOutcome.ASK_USER
    }

    /** Pertanyaan untuk pengguna saat track [kind] bermasalah, contoh "Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?". */
    fun askText(kind: TrackKind, error: DownloadError): String {
        val cause = when (error.kind) {
            ErrorKind.NOT_FOUND -> "link mati (HTTP 404)"
            ErrorKind.LINK_EXPIRED -> "link kedaluwarsa atau ditolak server" + (error.httpCode?.let { " (HTTP $it)" } ?: "")
            ErrorKind.TIMEOUT, ErrorKind.NETWORK -> "koneksi gagal"
            else -> error.message
        }
        return "${label(kind).replaceFirstChar { it.uppercase() }} gagal diunduh: $cause. Lanjutkan tanpa ${label(kind)}?"
    }

    /** Peringatan yang tersimpan di tugas setelah pengguna memilih lanjut tanpa track [kind]. */
    fun skippedText(kind: TrackKind): String = "${label(kind).replaceFirstChar { it.uppercase() }} dilewati atas pilihanmu."

    /** Pesan galat tugas bila track [kind] gagal dan outcome-nya FAIL_TASK. */
    fun failureText(kind: TrackKind, error: DownloadError): String = "Gagal mengunduh ${label(kind)}: ${error.message}"

    private fun label(kind: TrackKind): String = when (kind) {
        TrackKind.SUBTITLE -> "subtitle"
        TrackKind.AUDIO -> "audio"
        TrackKind.VIDEO -> "video"
    }
}
