// app/src/main/java/id/yomi/app/library/DownloadedSeries.kt
package id.yomi.app.library

/** Satu baris mentah dari database unduhan: anime dengan minimal satu episode selesai. */
data class DownloadedSeriesInput(
    /** Id unduhan: "<kunci sumber>/<alamat anime>". */
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val episodeCount: Int,
)

/** Satu kartu di tab Unduhan. */
data class DownloadedSeriesItem(
    val seriesId: String,
    val sourceKey: String,
    /** Alamat anime di sumber, untuk membuka halaman anime. */
    val ref: String,
    val title: String,
    val coverUrl: String?,
    val episodeCount: Int,
) {
    val countText: String get() = "$episodeCount episode"
}

/** Menyusun tab Unduhan dari baris database. Murni. */
object DownloadedSeries {

    /** Id unduhan "sumber/alamat" -> (kunci sumber, alamat); null bila salah satu bagian kosong. */
    fun parseId(seriesId: String): Pair<String, String>? {
        val slash = seriesId.indexOf('/')
        if (slash <= 0) return null
        val ref = seriesId.substring(slash + 1)
        return if (ref.isEmpty()) null else seriesId.substring(0, slash) to ref
    }

    /** Urutan dari database dipertahankan. Baris tanpa episode atau dengan id rusak dibuang. */
    fun build(rows: List<DownloadedSeriesInput>): List<DownloadedSeriesItem> = rows.mapNotNull { r ->
        if (r.episodeCount <= 0) return@mapNotNull null
        val (source, ref) = parseId(r.seriesId) ?: return@mapNotNull null
        DownloadedSeriesItem(
            seriesId = r.seriesId,
            sourceKey = source,
            ref = ref,
            title = r.title.ifBlank { "Tanpa judul" },
            coverUrl = r.coverUrl,
            episodeCount = r.episodeCount,
        )
    }
}
