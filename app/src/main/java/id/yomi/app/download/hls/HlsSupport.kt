// app/src/main/java/id/yomi/app/download/hls/HlsSupport.kt
package id.yomi.app.download.hls

/**
 * Kebijakan versi 1: playlist mana yang boleh diunduh. Mengembalikan null bila didukung, atau pesan
 * singkat berbahasa Indonesia untuk ditampilkan ke pengguna bila tidak. Pesan memberi alasan, bukan
 * cara menembusnya: enkripsi yang tidak didukung memang tidak didukung.
 *
 * [allowFmp4] false di D4 (hanya segmen TS); D5 menyalakannya.
 */
object HlsSupport {

    fun check(playlist: MediaPlaylist, allowFmp4: Boolean = false): String? {
        if (playlist.isLive) {
            return "Playlist ini live atau tidak lengkap (tanpa penanda akhir). Unduhan live belum didukung."
        }
        val keys = playlist.segments.mapNotNull { it.key }.distinct()
        for (key in keys) {
            if (!key.isAes128) {
                return "Enkripsi ${key.method} belum didukung. Hanya AES-128 yang bisa diunduh."
            }
            if (key.uri.isNullOrBlank()) return "Playlist terenkripsi tetapi alamat kuncinya tidak ada."
            val format = key.keyFormat
            if (format != null && !format.equals("identity", ignoreCase = true)) {
                return "Format kunci \"$format\" belum didukung."
            }
        }
        if (!allowFmp4 && playlist.segments.any { it.map != null }) {
            return "Playlist memakai segmen fMP4 (init segment). Itu belum didukung di tahap ini."
        }
        return null
    }
}
