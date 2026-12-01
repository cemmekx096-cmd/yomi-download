// app/src/main/java/id/yomi/app/download/http/WholeTransfer.kt
package id.yomi.app.download.http

import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import java.io.EOFException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Mengunduh seluruh file dengan satu permintaan tanpa Range, untuk server yang tidak mendukung Range
 * atau tidak memberi ukuran. Tidak bisa dilanjutkan: setiap percobaan mulai dari awal file.
 */
class WholeTransfer(
    private val transport: HttpTransport,
    private val limiter: RateLimiter,
    private val bufferSize: Int = 64 * 1024,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    /** Mengembalikan jumlah byte yang tertulis. [onBytes] dipanggil tiap n byte baru tertulis. */
    suspend fun transfer(url: String, headers: Map<String, String>, sink: RangeSink, onBytes: (Int) -> Unit): Long {
        val response = transport.execute(HttpRequestSpec(url, headers))
        val handle = coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) response.close() }
        try {
            if (response.statusCode != 200) {
                val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], nowMillis())
                throw DownloadFailure(DownloadError.fromHttpStatus(response.statusCode, retryAfter))
            }
            val expected = response.headers["content-length"]?.toLongOrNull()?.takeIf { it >= 0 }
            return withContext(Dispatchers.IO) {
                val buffer = ByteArray(bufferSize)
                var written = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val n = response.read(buffer, 0, buffer.size)
                    if (n < 0) break
                    if (n == 0) continue
                    limiter.acquire(n)
                    sink.write(written, buffer, 0, n)
                    written += n
                    onBytes(n)
                }
                if (expected != null && written != expected) {
                    throw EOFException("Koneksi terputus: $written dari $expected byte")
                }
                written
            }
        } finally {
            handle?.dispose()
            response.close()
        }
    }
}
