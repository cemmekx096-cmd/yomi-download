// app/src/main/java/id/yomi/app/download/hls/SingleFileHls.kt
package id.yomi.app.download.hls

/**
 * Playlist yang sebenarnya hanya satu file besar: semua segmen adalah potongan BYTERANGE dari
 * sumber yang sama dan menyambung dari byte 0. File itu bisa diunduh langsung sebagai satu file
 * (dengan Range paralel) tanpa mengunduh segmen satu per satu dan tanpa penggabungan.
 *
 * [totalBytes] adalah ujung rentang terakhir. Pemanggil membandingkannya dengan ukuran file dari
 * probe; bila berbeda, file di server berisi lebih (atau kurang) dari yang dirujuk playlist dan
 * sebaiknya jatuh ke unduhan per segmen.
 */
data class SingleFileHls(
    val uri: String,
    val totalBytes: Long,
    val segmentCount: Int,
    val durationSec: Double,
)

object SingleFileAnalysis {

    /**
     * Mengembalikan null bila bukan kasus ini: ada segmen tanpa BYTERANGE, sumber berbeda, rentang
     * tidak mulai dari 0, ada celah atau tumpang tindih, atau playlist memakai kunci atau init segment
     * (isi file tidak sama dengan susunan segmen biasa).
     */
    fun find(playlist: MediaPlaylist): SingleFileHls? {
        val segments = playlist.segments
        val first = segments.firstOrNull() ?: return null
        if (segments.any { it.key != null || it.map != null }) return null
        if (segments.any { it.uri != first.uri }) return null
        var expectedOffset = 0L
        for (segment in segments) {
            val range = segment.byteRange ?: return null
            if (range.length <= 0L || range.offset != expectedOffset) return null
            expectedOffset = range.endExclusive
        }
        return SingleFileHls(first.uri, expectedOffset, segments.size, playlist.totalDurationSec)
    }
}
