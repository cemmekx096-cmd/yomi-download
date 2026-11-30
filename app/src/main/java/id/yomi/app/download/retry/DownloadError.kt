// app/src/main/java/id/yomi/app/download/retry/DownloadError.kt
package id.yomi.app.download.retry

import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CancellationException
import javax.net.ssl.SSLException

/** Jenis kegagalan yang dibedakan oleh RetryPolicy. */
enum class ErrorKind {
    TIMEOUT,
    NETWORK,
    /** HTTP 429 atau 503: server minta pelan-pelan. */
    RATE_LIMITED,
    /** HTTP 401, 403, 410: link kedaluwarsa atau ditolak, minta link baru dari sumber. */
    LINK_EXPIRED,
    NOT_FOUND,
    /** HTTP 5xx selain 503. */
    SERVER_ERROR,
    /** HTTP 4xx lain: permintaan salah, mengulang tidak membantu. */
    CLIENT_ERROR,
    /** Server mengabaikan header Range (membalas seluruh file). */
    RANGE_NOT_SUPPORTED,
    /** File di server berubah (ETag atau ukuran), potongan lama tidak bisa dipakai. */
    VALIDATOR_CHANGED,
    DISK_FULL,
    CANCELLED,
    UNKNOWN,
}

/**
 * Satu kegagalan yang sudah diklasifikasi. Murni (tanpa Android); dibuat dari kode HTTP atau
 * exception oleh [fromHttpStatus] dan [fromThrowable], lalu diberikan ke RetryPolicy.
 */
data class DownloadError(
    val kind: ErrorKind,
    /** Pesan singkat untuk log dan untuk TaskState.error. */
    val message: String,
    val httpCode: Int? = null,
    /** Dari header Retry-After (milidetik), bila server memberikannya. */
    val retryAfterMs: Long? = null,
) {
    companion object {
        private const val MAX_CAUSE_DEPTH = 8
        private const val MAX_RETRY_AFTER_SECONDS = 86_400L

        /**
         * Pemetaan kode HTTP. Ini dugaan umum, bukan standar yang mengikat setiap server:
         * 401, 403, 410 dianggap link kedaluwarsa; 404 link mati; 416 file berubah; 429 dan 503 dibatasi.
         */
        fun fromHttpStatus(code: Int, retryAfterMs: Long? = null): DownloadError = when (code) {
            401, 403, 410 -> DownloadError(ErrorKind.LINK_EXPIRED, "Link kedaluwarsa atau ditolak (HTTP $code)", code)
            404 -> DownloadError(ErrorKind.NOT_FOUND, "File tidak ditemukan di server (HTTP 404)", code)
            408 -> DownloadError(ErrorKind.TIMEOUT, "Server membalas terlalu lama (HTTP 408)", code)
            416 -> DownloadError(ErrorKind.VALIDATOR_CHANGED, "File di server berubah (HTTP 416)", code)
            429, 503 -> DownloadError(ErrorKind.RATE_LIMITED, "Server membatasi permintaan (HTTP $code)", code, retryAfterMs)
            in 500..599 -> DownloadError(ErrorKind.SERVER_ERROR, "Server bermasalah (HTTP $code)", code)
            in 400..499 -> DownloadError(ErrorKind.CLIENT_ERROR, "Permintaan ditolak server (HTTP $code)", code)
            else -> DownloadError(ErrorKind.UNKNOWN, "Balasan HTTP tidak terduga ($code)", code)
        }

        /**
         * Pemetaan exception. Rantai penyebab (cause) ikut diperiksa, jadi IOException yang membungkus
         * SocketTimeoutException tetap dikenali sebagai TIMEOUT. Pengenalan "ruang habis" memakai teks
         * pesan (ENOSPC, "No space left"), itu dugaan yang bergantung pada pesan sistem.
         */
        fun fromThrowable(error: Throwable): DownloadError {
            if (error is CancellationException) return DownloadError(ErrorKind.CANCELLED, "Dibatalkan")
            var current: Throwable? = error
            var depth = 0
            while (current != null && depth < MAX_CAUSE_DEPTH) {
                val text = current.message.orEmpty()
                if (text.contains("ENOSPC", ignoreCase = true) || text.contains("No space left", ignoreCase = true)) {
                    return DownloadError(ErrorKind.DISK_FULL, "Ruang penyimpanan habis")
                }
                if (current is SocketTimeoutException) {
                    return DownloadError(ErrorKind.TIMEOUT, "Koneksi terlalu lama merespons")
                }
                if (current is UnknownHostException || current is ConnectException || current is NoRouteToHostException ||
                    current is SocketException || current is SSLException || current is EOFException
                ) {
                    return DownloadError(ErrorKind.NETWORK, "Gangguan jaringan")
                }
                val next = current.cause
                current = if (next === current) null else next
                depth++
            }
            return if (error is IOException) {
                DownloadError(ErrorKind.NETWORK, "Gangguan jaringan")
            } else {
                DownloadError(ErrorKind.UNKNOWN, error.message ?: error.javaClass.simpleName)
            }
        }

        /**
         * Membaca header Retry-After: angka detik ("120") atau tanggal HTTP ("Wed, 21 Oct 2015 07:28:00 GMT").
         * Hasilnya milidetik dari sekarang, dibatasi satu hari. Null bila kosong atau tidak terbaca.
         */
        fun parseRetryAfter(header: String?, nowMillis: Long): Long? {
            val value = header?.trim().orEmpty()
            if (value.isEmpty()) return null
            val seconds = value.toLongOrNull()
            if (seconds != null) {
                return if (seconds < 0) null else minOf(seconds, MAX_RETRY_AFTER_SECONDS) * 1000L
            }
            return try {
                val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
                format.timeZone = TimeZone.getTimeZone("GMT")
                format.isLenient = false
                val diff = format.parse(value)!!.time - nowMillis
                diff.coerceIn(0L, MAX_RETRY_AFTER_SECONDS * 1000L)
            } catch (_: ParseException) {
                null
            }
        }
    }
}
