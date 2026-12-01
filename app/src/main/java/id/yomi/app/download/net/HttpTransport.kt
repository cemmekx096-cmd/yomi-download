// app/src/main/java/id/yomi/app/download/net/HttpTransport.kt
package id.yomi.app.download.net

import id.yomi.app.download.retry.DownloadError
import java.io.Closeable

/**
 * Satu permintaan GET. Bila [rangeStart] diisi, header Range dan (bila ada) If-Range ditambahkan
 * otomatis; header Range atau If-Range dari [headers] diabaikan supaya tidak bentrok.
 */
data class HttpRequestSpec(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val rangeStart: Long? = null,
    /** Inklusif. Null berarti sampai akhir file. */
    val rangeEndInclusive: Long? = null,
    val ifRange: String? = null,
) {
    /** Header akhir yang dikirim ke server. */
    fun effectiveHeaders(): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for ((key, value) in headers) {
            val lower = key.lowercase()
            if (lower == "range" || lower == "if-range") continue
            result[key] = value
        }
        if (rangeStart != null) {
            result["Range"] = "bytes=$rangeStart-" + (rangeEndInclusive?.toString() ?: "")
            if (ifRange != null) result["If-Range"] = ifRange
        }
        return result
    }
}

/** Balasan HTTP yang isinya dibaca bertahap. Selalu panggil [close]. */
interface HttpResponse : Closeable {
    val statusCode: Int

    /** Nama header huruf kecil. */
    val headers: Map<String, String>

    /** Membaca ke [buffer]; mengembalikan jumlah byte, atau -1 bila habis. Memblokir thread. */
    fun read(buffer: ByteArray, offset: Int, length: Int): Int
}

/**
 * Pintu jaringan satu-satunya untuk pengunduh. Dengan antarmuka ini logika unduhan bisa dites memakai
 * server palsu. Implementasi nyata: OkHttpTransport. Kegagalan jaringan dilempar sebagai IOException.
 */
interface HttpTransport {
    suspend fun execute(spec: HttpRequestSpec): HttpResponse
}

/** Kegagalan yang sudah diklasifikasi, dilempar dari lapisan jaringan ke pengendali retry. */
class DownloadFailure(val error: DownloadError) : Exception(error.message) {
    companion object {
        /** Klasifikasi apa pun yang dilempar: DownloadFailure dipakai apa adanya, lainnya lewat fromThrowable. */
        fun errorOf(t: Throwable): DownloadError = (t as? DownloadFailure)?.error ?: DownloadError.fromThrowable(t)
    }
}
