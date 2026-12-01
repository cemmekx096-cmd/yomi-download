// app/src/main/java/id/yomi/app/download/http/HttpProber.kt
package id.yomi.app.download.http

import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.ProbeParser
import id.yomi.app.download.net.ProbeResult
import id.yomi.app.download.retry.DownloadError

/**
 * Memeriksa sebuah URL sebelum mengunduh: mengirim GET dengan "Range: bytes=0-0" dan membaca header.
 * Isi balasan tidak dibaca. Ini dugaan yang wajar dan lebih andal daripada HEAD, karena banyak server
 * media menolak atau salah menjawab HEAD; belum dicek terhadap penyedia nyata.
 */
class HttpProber(
    private val transport: HttpTransport,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    /** Melempar [DownloadFailure] bila server membalas kode gagal. */
    suspend fun probe(url: String, headers: Map<String, String>): ProbeResult {
        val response = transport.execute(HttpRequestSpec(url, headers, rangeStart = 0, rangeEndInclusive = 0))
        try {
            val code = response.statusCode
            if (code in 200..299) return ProbeParser.parse(code, response.headers)
            val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], nowMillis())
            throw DownloadFailure(DownloadError.fromHttpStatus(code, retryAfter))
        } finally {
            response.close()
        }
    }
}
