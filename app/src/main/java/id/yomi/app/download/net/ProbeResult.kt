// app/src/main/java/id/yomi/app/download/net/ProbeResult.kt
package id.yomi.app.download.net

/**
 * Hasil "probe" sebuah URL: apa yang diketahui dari header balasan sebelum mengunduh.
 * Dibuat oleh [ProbeParser] dari kode status dan header; tidak menyentuh jaringan.
 */
data class ProbeResult(
    val statusCode: Int,
    /** Ukuran total file; null bila server tidak memberi tahu. */
    val contentLength: Long?,
    /** True bila server terbukti menerima Range (206 atau Accept-Ranges: bytes). */
    val acceptsRanges: Boolean,
    val etag: String?,
    val lastModified: String?,
    val contentType: String?,
) {
    /** Boleh dibagi ke beberapa koneksi: Range diterima dan ukuran diketahui. */
    val canUseMultiConnection: Boolean get() = acceptsRanges && (contentLength ?: 0L) > 0L

    /**
     * Nilai header If-Range untuk melanjutkan unduhan. ETag kuat lebih disukai; ETag lemah (W/"...")
     * tidak boleh dipakai di If-Range, jadi jatuh ke Last-Modified. Null bila tidak ada validator.
     */
    fun ifRangeValue(): String? = when {
        etag != null && !etag.startsWith("W/") -> etag
        else -> lastModified
    }

    /** Validator yang disimpan untuk membandingkan "file berubah di server atau tidak" nanti. */
    fun validator(): String? = etag ?: lastModified
}

/** Membaca header balasan menjadi [ProbeResult]. Nama header tidak peka huruf besar/kecil. */
object ProbeParser {

    /**
     * [headers] boleh dari HEAD, GET, atau GET dengan "Range: bytes=0-0". Pada 206, ukuran total dibaca
     * dari Content-Range ("bytes 0-0/12345"), bukan Content-Length (yang hanya 1 byte).
     */
    fun parse(statusCode: Int, headers: Map<String, String>): ProbeResult {
        val h = headers.entries.associate { it.key.trim().lowercase() to it.value.trim() }
        val rangeTotal = parseContentRangeTotal(h["content-range"])
        val length = when {
            statusCode == 206 -> rangeTotal
            else -> h["content-length"]?.toLongOrNull()?.takeIf { it >= 0 }
        }
        val acceptsRanges = statusCode == 206 ||
            h["accept-ranges"]?.contains("bytes", ignoreCase = true) == true
        return ProbeResult(
            statusCode = statusCode,
            contentLength = length,
            acceptsRanges = acceptsRanges,
            etag = h["etag"]?.takeIf { it.isNotEmpty() },
            lastModified = h["last-modified"]?.takeIf { it.isNotEmpty() },
            contentType = h["content-type"]?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
        )
    }

    /** "bytes 0-0/12345" menghasilkan 12345. Total berupa tanda bintang (tidak diketahui) atau format lain menghasilkan null. */
    internal fun parseContentRangeTotal(value: String?): Long? {
        val total = value?.substringAfterLast('/', "")?.trim() ?: return null
        return total.toLongOrNull()?.takeIf { it > 0 }
    }

    /**
     * Apakah balasan dari permintaan Range benar-benar menghormati Range: 206 berarti ya; 200 berarti
     * server mengirim seluruh file (Range diabaikan) sehingga harus pakai satu koneksi.
     */
    fun honoredRange(statusCode: Int): Boolean = statusCode == 206
}
