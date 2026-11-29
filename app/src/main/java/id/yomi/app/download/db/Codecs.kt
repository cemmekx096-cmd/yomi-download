// app/src/main/java/id/yomi/app/download/db/Codecs.kt
package id.yomi.app.download.db

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.PartStatus
import id.yomi.app.download.model.TrackKind
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Pengubah nilai untuk kolom database. Murni (tanpa Android dan tanpa Room) supaya bisa dites di JVM.
 * Room hanya menyimpan String; bentuk yang lebih kaya (header, daftar id) dikodekan di sini.
 */

private const val CHARSET = "UTF-8"

private fun enc(text: String): String = URLEncoder.encode(text, CHARSET)

private fun dec(text: String): String = URLDecoder.decode(text, CHARSET)

/**
 * Header HTTP (Referer, User-Agent, Cookie, token) <-> satu String, bentuk "k1=v1&k2=v2" dengan
 * nilai di-percent-encode. Aman untuk karakter apa saja, termasuk '=', '&', '%', '+', spasi, dan Unicode.
 * Nama header yang kembar (huruf besar kecil berbeda) tidak digabung; yang terakhir menang.
 */
object HeaderCodec {
    fun encode(headers: Map<String, String>): String =
        headers.entries.joinToString("&") { enc(it.key) + "=" + enc(it.value) }

    /** Toleran: pasangan yang rusak dilewati, bukan melempar galat (data lama atau terpotong). */
    fun decode(text: String?): Map<String, String> {
        if (text.isNullOrEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in text.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            try {
                result[dec(pair.substring(0, eq))] = dec(pair.substring(eq + 1))
            } catch (_: IllegalArgumentException) {
                // pasangan rusak (mis. "%zz"): lewati
            }
        }
        return result
    }
}

/**
 * Daftar id (audio, subtitle) <-> satu String dipisah koma, tiap item di-percent-encode.
 * Item kosong dibuang (id yang sah tidak pernah kosong), jadi daftar kosong dan daftar berisi
 * string kosong sama-sama menjadi "".
 */
object StringListCodec {
    fun encode(items: List<String>): String =
        items.filter { it.isNotEmpty() }.joinToString(",") { enc(it) }

    fun decode(text: String?): List<String> {
        if (text.isNullOrEmpty()) return emptyList()
        val result = ArrayList<String>()
        for (part in text.split(',')) {
            if (part.isEmpty()) continue
            try {
                result += dec(part)
            } catch (_: IllegalArgumentException) {
                // item rusak: lewati
            }
        }
        return result
    }
}

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
    enumValues<T>().firstOrNull { it.name == name }

/**
 * Nama konstanta enum di database <-> enum. Nama yang tidak dikenal (mis. database dari versi lain)
 * ditangani begini:
 * - status task tidak dikenal menjadi FAILED (pengguna bisa coba lagi, tidak jalan sendiri);
 * - status bagian tidak dikenal menjadi PENDING (bagian itu diunduh ulang, paling aman);
 * - jenis track dan tipe unduhan tidak bisa ditebak, jadi melempar IllegalArgumentException.
 */
object EnumCodec {
    fun status(name: String): DownloadStatus = enumOrNull<DownloadStatus>(name) ?: DownloadStatus.FAILED

    fun partStatus(name: String): PartStatus = enumOrNull<PartStatus>(name) ?: PartStatus.PENDING

    fun trackKind(name: String): TrackKind =
        enumOrNull<TrackKind>(name) ?: throw IllegalArgumentException("TrackKind tidak dikenal: $name")

    fun downloadType(name: String): DownloadType =
        enumOrNull<DownloadType>(name) ?: throw IllegalArgumentException("DownloadType tidak dikenal: $name")
}
