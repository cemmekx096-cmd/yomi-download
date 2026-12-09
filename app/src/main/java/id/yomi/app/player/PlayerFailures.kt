// app/src/main/java/id/yomi/app/player/PlayerFailures.kt
package id.yomi.app.player

import id.yomi.app.contract.PlayerError

/** Golongan kegagalan pemutaran. Lapisan Android menerjemahkan kode Media3 ke sini. */
enum class FailureKind {
    NO_NETWORK,
    TIMEOUT,
    HTTP_REJECTED, // 401, 403, 410: link ditolak atau kedaluwarsa
    HTTP_NOT_FOUND,
    HTTP_OTHER,
    FILE_MISSING,
    UNSUPPORTED_FORMAT,
    DECODER,
    UNKNOWN,
}

/** Menyusun pesan kesalahan berbahasa sederhana untuk pengguna. Murni dan teruji. */
object PlayerFailures {

    /** Golongan dari status HTTP. Null bila statusnya bukan kesalahan. */
    fun kindOfHttp(status: Int): FailureKind? = when {
        status in 200..399 -> null
        status == 401 || status == 403 || status == 410 -> FailureKind.HTTP_REJECTED
        status == 404 -> FailureKind.HTTP_NOT_FOUND
        else -> FailureKind.HTTP_OTHER
    }

    /**
     * @param httpStatus status HTTP bila diketahui (dipakai di pesan).
     * @param isLocal true bila yang diputar file di perangkat.
     */
    fun describe(kind: FailureKind, httpStatus: Int? = null, isLocal: Boolean = false): PlayerError {
        val code = httpStatus?.let { " (HTTP $it)" }.orEmpty()
        return when (kind) {
            FailureKind.NO_NETWORK -> PlayerError("Tidak ada koneksi internet. Periksa jaringan lalu coba lagi.", canRetry = true)
            FailureKind.TIMEOUT -> PlayerError("Server terlalu lama merespons. Coba lagi.", canRetry = true)
            FailureKind.HTTP_REJECTED -> PlayerError("Link putar ditolak atau sudah kedaluwarsa$code. Coba lagi untuk meminta link baru.", canRetry = true)
            FailureKind.HTTP_NOT_FOUND -> PlayerError("Video tidak ditemukan di server$code.", canRetry = false)
            FailureKind.HTTP_OTHER -> PlayerError("Server menolak permintaan$code. Coba lagi nanti.", canRetry = true)
            FailureKind.FILE_MISSING ->
                if (isLocal) {
                    PlayerError("File video tidak ditemukan. Mungkin sudah dihapus atau dipindahkan.", canRetry = false)
                } else {
                    PlayerError("Video tidak ditemukan$code.", canRetry = false)
                }
            FailureKind.UNSUPPORTED_FORMAT -> PlayerError("Format video ini tidak bisa diputar.", canRetry = false)
            FailureKind.DECODER -> PlayerError("Perangkat gagal memutar video ini (dekoder bermasalah).", canRetry = false)
            FailureKind.UNKNOWN -> PlayerError("Pemutaran gagal.", canRetry = true)
        }
    }
}
