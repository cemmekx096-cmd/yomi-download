// app/src/main/java/id/yomi/app/download/storage/SeriesMeta.kt
package id.yomi.app.download.storage

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus

/** Satu episode terunduh di dalam file penanda folder. */
data class MetaEpisode(
    val episodeId: String,
    val label: String,
    /** Nama file sebenarnya di folder (bisa berbeda dari rencana bila ada bentrok nama). */
    val fileName: String,
    val sizeBytes: Long,
    val completedAtMillis: Long,
)

/** Isi file penanda satu folder judul. Dipakai untuk indeks ulang unduhan dari folder. */
data class SeriesMeta(
    val seriesId: String,
    val seriesTitle: String,
    val sourceName: String?,
    val coverUrl: String?,
    val episodes: List<MetaEpisode>,
)

/**
 * File penanda `.yomi.json` di tiap folder judul (di samping `.nomedia`). Murni: hanya membuat
 * teks JSON, tanpa org.json (yang tidak tersedia di tes JVM). Selalu ditulis ulang utuh dari
 * database, jadi tidak perlu membaca atau menggabung isi lama.
 */
object SeriesMetaJson {

    const val FILE_NAME = ".yomi.json"
    const val VERSION = 1

    /** Membangun penanda dari task selesai milik satu anime. Null bila belum ada yang selesai. */
    fun fromTasks(tasks: List<DownloadTaskEntity>): SeriesMeta? {
        val done = tasks.filter { it.status == DownloadStatus.COMPLETED }
        if (done.isEmpty()) return null
        val latest = done.maxByOrNull { it.completedAtMillis ?: it.updatedAtMillis }!!
        val episodes = done
            .sortedWith(compareBy<DownloadTaskEntity> { it.episodeNumber ?: Float.MAX_VALUE }.thenBy { it.id })
            .map { task ->
                MetaEpisode(
                    episodeId = task.episodeId,
                    label = task.episodeLabel,
                    fileName = task.finalUri?.substringAfterLast('/')?.takeIf { it.isNotEmpty() } ?: task.fileName,
                    sizeBytes = task.bytesTotal ?: task.bytesDone,
                    completedAtMillis = task.completedAtMillis ?: task.updatedAtMillis,
                )
            }
        return SeriesMeta(
            seriesId = latest.seriesId,
            seriesTitle = latest.seriesTitle,
            sourceName = latest.sourceName,
            coverUrl = latest.coverUrl,
            episodes = episodes,
        )
    }

    fun encode(meta: SeriesMeta): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"version\": ").append(VERSION).append(",\n")
        sb.append("  \"seriesId\": ").append(quote(meta.seriesId)).append(",\n")
        sb.append("  \"seriesTitle\": ").append(quote(meta.seriesTitle)).append(",\n")
        sb.append("  \"sourceName\": ").append(quoteOrNull(meta.sourceName)).append(",\n")
        sb.append("  \"coverUrl\": ").append(quoteOrNull(meta.coverUrl)).append(",\n")
        if (meta.episodes.isEmpty()) {
            sb.append("  \"episodes\": []\n")
        } else {
            sb.append("  \"episodes\": [\n")
            meta.episodes.forEachIndexed { index, e ->
                sb.append("    {\n")
                sb.append("      \"episodeId\": ").append(quote(e.episodeId)).append(",\n")
                sb.append("      \"label\": ").append(quote(e.label)).append(",\n")
                sb.append("      \"fileName\": ").append(quote(e.fileName)).append(",\n")
                sb.append("      \"sizeBytes\": ").append(e.sizeBytes).append(",\n")
                sb.append("      \"completedAtMillis\": ").append(e.completedAtMillis).append('\n')
                sb.append("    }").append(if (index < meta.episodes.lastIndex) ",\n" else "\n")
            }
            sb.append("  ]\n")
        }
        sb.append("}\n")
        return sb.toString()
    }

    private fun quoteOrNull(text: String?): String = if (text == null) "null" else quote(text)

    /** String JSON: tanda kutip, garis miring terbalik, dan karakter kontrol di-escape. Unicode lain apa adanya (UTF-8). */
    private fun quote(text: String): String {
        val sb = StringBuilder(text.length + 2)
        sb.append('"')
        for (ch in text) {
            when {
                ch == '"' -> sb.append("\\\"")
                ch == '\\' -> sb.append("\\\\")
                ch == '\n' -> sb.append("\\n")
                ch == '\r' -> sb.append("\\r")
                ch == '\t' -> sb.append("\\t")
                ch == '\b' -> sb.append("\\b")
                ch == '\u000C' -> sb.append("\\f")
                ch.code < 0x20 -> sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
