// app/src/main/java/id/yomi/app/download/tracks/ExtraTrackCodec.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind

/**
 * Mengubah daftar track tambahan (audio dan subtitle) menjadi satu String untuk kolom database dan
 * sebaliknya. Track video tidak termasuk: video tetap di kolom mediaUrl.
 *
 * Satu track per baris, empat kolom dipisah tab: jenis (A atau S), mode (h = HLS, f = file),
 * ekstensi, lalu link. Link ditaruh paling akhir dan tidak pernah dipecah lagi, jadi karakter apa pun
 * di dalam link aman, kecuali tab dan baris baru yang ditolak saat menyimpan.
 *
 * Murni, tanpa Android dan tanpa Room.
 */
object ExtraTrackCodec {
    private const val SEP = '\t'

    /** Hanya AUDIO dan SUBTITLE yang boleh; urutan dipertahankan. Melempar bila ada VIDEO atau link berisi tab/baris baru. */
    fun encode(tracks: List<TrackSpec>): String = tracks.joinToString("\n") { t ->
        val letter = when (t.kind) {
            TrackKind.AUDIO -> 'A'
            TrackKind.SUBTITLE -> 'S'
            TrackKind.VIDEO -> throw IllegalArgumentException("Track video tidak disimpan sebagai track tambahan")
        }
        require(t.url.none { it == '\t' || it == '\n' || it == '\r' }) { "Link berisi tab atau baris baru: ${t.url}" }
        require(t.extension.none { it == '\t' || it == '\n' || it == '\r' }) { "Ekstensi tidak valid: ${t.extension}" }
        "$letter$SEP${if (t.hls) 'h' else 'f'}$SEP${t.extension}$SEP${t.url}"
    }

    /** Hasil pengodean ulang tanpa track berjenis [kind]. Baris rusak ikut terbuang; urutan sisanya tetap. */
    fun without(text: String?, kind: TrackKind): String = encode(decode(text).filter { it.kind != kind })

    /** Toleran: baris rusak dilewati (data lama atau terpotong), bukan melempar galat. */
    fun decode(text: String?): List<TrackSpec> {
        if (text.isNullOrEmpty()) return emptyList()
        val result = ArrayList<TrackSpec>()
        for (line in text.split('\n')) {
            val parts = line.split(SEP, limit = 4)
            if (parts.size != 4) continue
            val kind = when (parts[0]) {
                "A" -> TrackKind.AUDIO
                "S" -> TrackKind.SUBTITLE
                else -> continue
            }
            val hls = when (parts[1]) {
                "h" -> true
                "f" -> false
                else -> continue
            }
            if (parts[3].isBlank()) continue
            result += TrackSpec(kind, parts[3], hls, parts[2])
        }
        return result
    }
}
