// app/src/test/java/id/yomi/app/download/testutil/FakeHttpTransport.kt
package id.yomi.app.download.testutil

import id.yomi.app.download.net.HttpRequestSpec
import id.yomi.app.download.net.HttpResponse
import id.yomi.app.download.net.HttpTransport
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Server palsu di memori untuk tes. Mendukung Range (206 dan Content-Range), If-Range, ETag, dan
 * kegagalan yang bisa diatur: status error terjadwal, koneksi putus di tengah, server tanpa Range.
 */
class FakeHttpTransport(
    var data: ByteArray,
    var etag: String? = "\"v1\"",
    var supportsRange: Boolean = true,
) : HttpTransport {

    val requests = CopyOnWriteArrayList<HttpRequestSpec>()
    val responses = CopyOnWriteArrayList<FakeResponse>()

    /** Status untuk permintaan berikutnya (sekali pakai, berurutan). Pasangan kode ke header tambahan. */
    val scripted = ConcurrentLinkedQueue<Pair<Int, Map<String, String>>>()

    /** Bila diisi, respons berikutnya yang membawa isi putus (IOException) setelah sebanyak ini byte. Sekali pakai. */
    @Volatile var cutAfterBytes: Int? = null

    fun script(code: Int, headers: Map<String, String> = emptyMap()) { scripted.add(code to headers) }

    override suspend fun execute(spec: HttpRequestSpec): HttpResponse {
        requests += spec
        scripted.poll()?.let { (code, headers) -> return register(FakeResponse(code, headers, ByteArray(0), null)) }

        val baseHeaders = HashMap<String, String>()
        etag?.let { baseHeaders["etag"] = it }
        if (supportsRange) baseHeaders["accept-ranges"] = "bytes"

        val start = spec.rangeStart
        if (start == null || !supportsRange || (spec.ifRange != null && spec.ifRange != etag)) {
            baseHeaders["content-length"] = data.size.toString()
            return register(FakeResponse(200, baseHeaders, data, takeCut()))
        }
        if (start >= data.size) {
            baseHeaders["content-range"] = "bytes */${data.size}"
            return register(FakeResponse(416, baseHeaders, ByteArray(0), null))
        }
        val end = minOf(spec.rangeEndInclusive ?: (data.size - 1L), data.size - 1L)
        val body = data.copyOfRange(start.toInt(), end.toInt() + 1)
        baseHeaders["content-range"] = "bytes $start-$end/${data.size}"
        baseHeaders["content-length"] = body.size.toString()
        return register(FakeResponse(206, baseHeaders, body, takeCut()))
    }

    private fun takeCut(): Int? {
        val cut = cutAfterBytes
        cutAfterBytes = null
        return cut
    }

    private fun register(r: FakeResponse): FakeResponse { responses += r; return r }
}

class FakeResponse(
    override val statusCode: Int,
    override val headers: Map<String, String>,
    private val body: ByteArray,
    private val cutAfter: Int?,
) : HttpResponse {
    @Volatile var closed = false
    private var position = 0

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (closed) throw IOException("Stream closed")
        if (cutAfter != null && position >= cutAfter) throw IOException("Connection reset")
        if (position >= body.size) return -1
        var n = minOf(length, body.size - position)
        if (cutAfter != null) n = minOf(n, cutAfter - position)
        System.arraycopy(body, position, buffer, offset, n)
        position += n
        return n
    }

    override fun close() { closed = true }
}

/** Data uji deterministik: byte ke-i bernilai (i * 31 + 7) mod 256. */
fun testBytes(size: Int): ByteArray = ByteArray(size) { ((it * 31 + 7) and 0xFF).toByte() }
