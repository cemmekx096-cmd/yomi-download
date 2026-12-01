// app/src/main/java/id/yomi/app/download/http/ChunkTransfer.kt
package id.yomi.app.download.http

import id.yomi.app.download.chunk.ChunkRange
import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport
import id.yomi.app.download.net.RateLimiter
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import java.io.EOFException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Mengunduh satu potongan ([ChunkRange]) dengan satu permintaan Range dan menulisnya ke [RangeSink]
 * pada posisi yang benar. Tidak mengulang sendiri: kegagalan dilempar sebagai [DownloadFailure]
 * (sudah diklasifikasi) atau IOException, dan pengendali retry yang memutuskan.
 */
class ChunkTransfer(
    private val transport: HttpTransport,
    private val limiter: RateLimiter,
    private val bufferSize: Int = 64 * 1024,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    /**
     * Mengunduh [chunk] mulai dari byte ke-[alreadyDone] (yang sudah tertulis). [onBytes] dipanggil
     * setiap kali n byte baru tertulis. [ifRange] (ETag kuat atau Last-Modified) memastikan file di
     * server tidak berubah sejak potongan sebelumnya.
     */
    suspend fun transfer(
        url: String,
        headers: Map<String, String>,
        chunk: ChunkRange,
        alreadyDone: Long,
        ifRange: String?,
        sink: RangeSink,
        onBytes: (Int) -> Unit,
    ) {
        val start = chunk.start + alreadyDone
        if (start > chunk.endInclusive) return
        val response = transport.execute(HttpRequestSpec(url, headers, start, chunk.endInclusive, ifRange))
        // Pembatalan menutup balasan supaya pembacaan yang sedang menunggu ikut berhenti.
        val handle = coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) response.close() }
        try {
            validate(response, start, ifRange != null)
            withContext(Dispatchers.IO) { copy(response, chunk, start, sink, onBytes) }
        } finally {
            handle?.dispose()
            response.close()
        }
    }

    private suspend fun copy(response: HttpResponse, chunk: ChunkRange, start: Long, sink: RangeSink, onBytes: (Int) -> Unit) {
        val buffer = ByteArray(bufferSize)
        var position = start
        while (position <= chunk.endInclusive) {
            coroutineContext.ensureActive()
            val want = minOf(buffer.size.toLong(), chunk.endInclusive - position + 1).toInt()
            val n = response.read(buffer, 0, want)
            if (n < 0) throw EOFException("Koneksi terputus sebelum potongan ${chunk.index} selesai")
            if (n == 0) continue
            limiter.acquire(n)
            sink.write(position, buffer, 0, n)
            position += n
            onBytes(n)
        }
    }

    private fun validate(response: HttpResponse, start: Long, sentIfRange: Boolean) {
        val code = response.statusCode
        when {
            code == 206 -> {
                val from = contentRangeStart(response.headers["content-range"])
                if (from != null && from != start) {
                    throw DownloadFailure(DownloadError(ErrorKind.RANGE_NOT_SUPPORTED, "Server membalas rentang yang salah ($from, diminta $start)", code))
                }
            }
            // Server mengirim seluruh file. Dengan If-Range artinya file berubah; tanpa itu Range diabaikan.
            code == 200 -> throw DownloadFailure(
                if (sentIfRange) DownloadError(ErrorKind.VALIDATOR_CHANGED, "File di server berubah", code)
                else DownloadError(ErrorKind.RANGE_NOT_SUPPORTED, "Server tidak mendukung Range", code),
            )
            else -> {
                val retryAfter = DownloadError.parseRetryAfter(response.headers["retry-after"], nowMillis())
                throw DownloadFailure(DownloadError.fromHttpStatus(code, retryAfter))
            }
        }
    }

    /** "bytes 100-199/1000" menghasilkan 100. */
    private fun contentRangeStart(value: String?): Long? =
        value?.trim()?.removePrefix("bytes")?.trim()?.substringBefore('-')?.trim()?.toLongOrNull()
}
