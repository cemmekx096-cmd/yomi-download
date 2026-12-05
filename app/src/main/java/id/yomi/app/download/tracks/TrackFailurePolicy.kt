// app/src/main/java/id/yomi/app/download/tracks/TrackFailurePolicy.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind

/** Apa yang dilakukan pada seluruh tugas ketika satu track gagal (setelah semua percobaan ulang habis). */
enum class TrackOutcome {
    /** Track dilewati, tugas lanjut; pengguna diberi peringatan. */
    WARN_AND_CONTINUE,

    /** Seluruh tugas gagal dengan pesan jelas. */
    FAIL_TASK,

    /** Seluruh tugas dijeda (masalah ada di perangkat, bukan di link), bisa dilanjutkan. */
    PAUSE_TASK,
}

/**
 * Aturan kegagalan per jenis track (keputusan pemilik proyek):
 *  - Subtitle dengan link mati: peringatan, unduhan lanjut. Video dan audio tetap diunduh.
 *  - Video atau audio gagal: tugas gagal (video tanpa suara atau tanpa gambar bukan hasil yang berguna).
 *    Aturan untuk audio adalah bawaan yang saya pilih; belum dikonfirmasi pemilik proyek.
 *  - Ruang habis: tugas dijeda, apa pun jenis track-nya.
 * Masalah mixing atau format subtitle (penggabungan ke file video) bukan kegagalan unduh dan diputuskan
 * terpisah di tahap Muxer.
 * Murni, tanpa Android.
 */
object TrackFailurePolicy {

    fun decide(kind: TrackKind, error: ErrorKind): TrackOutcome = when {
        error == ErrorKind.DISK_FULL -> TrackOutcome.PAUSE_TASK
        error == ErrorKind.CANCELLED -> TrackOutcome.FAIL_TASK
        kind == TrackKind.SUBTITLE -> TrackOutcome.WARN_AND_CONTINUE
        else -> TrackOutcome.FAIL_TASK
    }

    /** Teks peringatan untuk track yang dilewati. */
    fun warningText(kind: TrackKind, error: DownloadError): String {
        val what = when (kind) {
            TrackKind.SUBTITLE -> "Subtitle"
            TrackKind.AUDIO -> "Audio"
            TrackKind.VIDEO -> "Video"
        }
        val cause = when (error.kind) {
            ErrorKind.NOT_FOUND -> "link mati (HTTP 404)"
            ErrorKind.LINK_EXPIRED -> "link kedaluwarsa atau ditolak server" + (error.httpCode?.let { " (HTTP $it)" } ?: "")
            ErrorKind.TIMEOUT, ErrorKind.NETWORK -> "koneksi gagal"
            else -> error.message
        }
        return "$what tidak terunduh: $cause. Unduhan lain tetap berjalan."
    }

    /** Pesan galat tugas bila track [kind] gagal dan outcome-nya FAIL_TASK. */
    fun failureText(kind: TrackKind, error: DownloadError): String {
        val what = when (kind) {
            TrackKind.SUBTITLE -> "subtitle"
            TrackKind.AUDIO -> "audio"
            TrackKind.VIDEO -> "video"
        }
        return "Gagal mengunduh $what: ${error.message}"
    }
}
