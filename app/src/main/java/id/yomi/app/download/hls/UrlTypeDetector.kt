// app/src/main/java/id/yomi/app/download/hls/UrlTypeDetector.kt
package id.yomi.app.download.hls

import id.yomi.app.download.model.DownloadType

/** Yang diketahui tentang sebuah URL sebelum memilih cara mengunduhnya. Semua kolom boleh kosong kecuali [url]. */
data class DetectionInput(
    val url: String,
    /** Content-Type dari probe (sudah huruf kecil tanpa parameter), atau null. */
    val contentType: String? = null,
    /** Beberapa KB pertama isi balasan sebagai teks, atau null bila belum dibaca. */
    val headText: String? = null,
    /** Hasil probe Range; null bila belum diketahui. */
    val acceptsRanges: Boolean? = null,
    val contentLength: Long? = null,
    /** Pilihan paksa dari pengguna; mengalahkan semua deteksi. */
    val forcedType: DownloadType? = null,
)

/**
 * [confident] false berarti tebakan dari Content-Type atau ekstensi tanpa melihat isi; pemanggil
 * sebaiknya membaca isi awalnya dan memanggil lagi dengan headText. [reason] untuk log.
 */
data class Detection(val type: DownloadType, val confident: Boolean, val reason: String)

/**
 * Menentukan jenis unduhan (blueprint 1.5). Urutan bukti: pilihan paksa, isi awal (kebenaran
 * tertinggi: playlist HLS selalu diawali #EXTM3U), Content-Type, ekstensi sebagai cadangan, lalu
 * kemampuan Range untuk file biasa. Murni, tanpa jaringan.
 *
 * Bila isi awal ada tetapi bukan playlist, Content-Type dan ekstensi diabaikan: itu kemungkinan
 * halaman galat (HTML 403) yang kebetulan diberi nama .m3u8.
 */
object UrlTypeDetector {

    private val HLS_CONTENT_TYPES = listOf("mpegurl", "x-mpegurl", "vnd.apple.mpegurl")

    fun detect(input: DetectionInput): Detection {
        input.forcedType?.let { return Detection(it, true, "dipaksa pengguna") }

        val head = input.headText?.removePrefix("﻿")?.trimStart()
        if (head != null && head.isNotEmpty()) {
            if (head.startsWith("#EXTM3U")) {
                val master = head.contains("#EXT-X-STREAM-INF")
                val type = if (master) DownloadType.HLS_MASTER else DownloadType.HLS_MEDIA
                return Detection(type, true, "isi diawali #EXTM3U" + if (master) " dan memuat STREAM-INF" else "")
            }
            return plainFile(input, "isi bukan playlist HLS")
        }

        val ct = input.contentType
        if (ct != null && HLS_CONTENT_TYPES.any { ct.endsWith(it) }) {
            return Detection(DownloadType.HLS_MEDIA, false, "Content-Type $ct (isi belum dibaca)")
        }
        if (hasPlaylistExtension(input.url)) {
            return Detection(DownloadType.HLS_MEDIA, false, "ekstensi playlist (isi belum dibaca)")
        }
        return plainFile(input, "bukan HLS")
    }

    private fun plainFile(input: DetectionInput, why: String): Detection {
        val range = input.acceptsRanges == true && (input.contentLength ?: 0L) > 0L
        return if (range) {
            Detection(DownloadType.HTTP_RANGE, true, "$why; Range diterima dan ukuran ${input.contentLength}")
        } else {
            val missing = if (input.acceptsRanges != true) "Range tidak terbukti" else "ukuran tidak diketahui"
            Detection(DownloadType.HTTP_SINGLE, true, "$why; $missing, satu koneksi")
        }
    }

    private fun hasPlaylistExtension(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return path.endsWith(".m3u8") || path.endsWith(".m3u")
    }
}
