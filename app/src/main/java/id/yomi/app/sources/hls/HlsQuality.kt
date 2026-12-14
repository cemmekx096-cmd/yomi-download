// app/src/main/java/id/yomi/app/sources/hls/HlsQuality.kt
package id.yomi.app.sources.hls

/** Label dan urutan kualitas varian HLS. */
object HlsQuality {

    /** "720p" bila tinggi diketahui; kalau tidak nama dari playlist; kalau tidak "NNN kbps"; terakhir "Video". */
    fun label(v: HlsVariant): String = when {
        v.height > 0 -> "${v.height}p"
        !v.name.isNullOrBlank() -> v.name
        v.bandwidth > 0 -> "${v.bandwidth / 1000} kbps"
        else -> "Video"
    }

    /** Dari yang terbaik: tinggi besar dulu, lalu bandwidth besar. Urutan asli dipertahankan bila sama. */
    fun sortedBestFirst(variants: List<HlsVariant>): List<HlsVariant> =
        variants.sortedWith(compareByDescending<HlsVariant> { it.height }.thenByDescending { it.bandwidth })
}
