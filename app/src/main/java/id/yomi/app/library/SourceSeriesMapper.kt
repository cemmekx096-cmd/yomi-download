// app/src/main/java/id/yomi/app/library/SourceSeriesMapper.kt
package id.yomi.app.library

import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId

/** Data anime dari sumber (bentuk SAnime) dalam tipe sederhana agar pemetaannya bisa dites tanpa Android. */
data class SourceAnimeData(
    val url: String,
    val title: String,
    val thumbnailUrl: String?,
    val description: String?,
    /** Genre dipisah koma, seperti di SAnime. */
    val genre: String?,
    /** Kode status SAnime: 1 berlangsung, 2 selesai, 4 selesai terbit, 6 jeda. */
    val status: Int,
)

object SourceSeriesMapper {

    fun toInfo(sourceKey: String, data: SourceAnimeData, totalEpisodes: Int): SeriesInfo = SeriesInfo(
        id = SeriesId(SeriesIds.of(sourceKey, data.url)),
        sourceId = SourceId(sourceKey),
        title = data.title,
        coverUrl = data.thumbnailUrl?.takeIf { it.isNotBlank() },
        description = data.description?.trim()?.takeIf { it.isNotEmpty() },
        genres = splitGenres(data.genre),
        status = statusOf(data.status),
        languageTag = null,
        languageLabel = null,
        totalEpisodes = totalEpisodes.coerceAtLeast(0),
    )

    fun statusOf(code: Int): SeriesStatus = when (code) {
        1 -> SeriesStatus.ONGOING
        2, 4 -> SeriesStatus.COMPLETED
        6 -> SeriesStatus.ON_HIATUS
        else -> SeriesStatus.UNKNOWN
    }

    fun splitGenres(genre: String?): List<String> =
        genre.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}
