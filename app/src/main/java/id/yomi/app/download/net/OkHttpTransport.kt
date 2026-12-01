// app/src/main/java/id/yomi/app/download/net/OkHttpTransport.kt
package id.yomi.app.download.net

import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import java.io.InputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Penghubung HttpTransport ke OkHttp. Sengaja tipis: tanpa logika unduhan. Penggunaan API OkHttp
 * 5.0.0-alpha.14 di sini (execute, code, headers.names, body.byteStream) belum terbukti sebelum
 * build di Actions.
 */
class OkHttpTransport(private val client: OkHttpClient) : HttpTransport {

    override suspend fun execute(spec: HttpRequestSpec): HttpResponse = withContext(Dispatchers.IO) {
        val builder = try {
            Request.Builder().url(spec.url)
        } catch (e: IllegalArgumentException) {
            throw DownloadFailure(DownloadError(ErrorKind.CLIENT_ERROR, "URL tidak valid: ${spec.url}"))
        }
        for ((key, value) in spec.effectiveHeaders()) builder.header(key, value)
        val call = client.newCall(builder.build())
        // Pembatalan coroutine membatalkan panggilan yang sedang menunggu balasan.
        val handle = coroutineContext[Job]?.invokeOnCompletion { cause -> if (cause != null) call.cancel() }
        try {
            OkHttpResponse(call.execute())
        } finally {
            handle?.dispose()
        }
    }
}

private class OkHttpResponse(private val response: Response) : HttpResponse {
    private val stream: InputStream by lazy { response.body.byteStream() }

    override val statusCode: Int = response.code

    override val headers: Map<String, String> = buildMap {
        for (name in response.headers.names()) {
            response.header(name)?.let { put(name.lowercase(), it) }
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = stream.read(buffer, offset, length)

    override fun close() = response.close()
}
