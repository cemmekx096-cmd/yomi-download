// app/src/main/java/id/yomi/app/download/manager/EpisodeTaskBuilder.kt
package id.yomi.app.download.manager

import id.yomi.app.contract.StreamKind
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.repository.NewTask

/** Bahan untuk satu unduhan episode, sudah lepas dari kelas extension. */
data class EpisodeDownloadInput(
    /** Kunci sumber, contoh "kisskh". Dipakai membentuk id yang stabil. */
    val sourceKey: String,
    val sourceName: String,
    /** Id judul di sumber (url anime). */
    val seriesRef: String,
    val seriesTitle: String,
    val coverUrl: String?,
    /** Id episode di sumber (url episode). */
    val episodeRef: String,
    val episodeName: String,
    val episodeNumber: Float?,
    val mediaUrl: String,
    val headers: Map<String, String>,
    val kind: StreamKind,
    /** Label kualitas video terpilih, contoh "720p"; dicatat sebagai id varian. */
    val quality: String?,
)

/**
 * Menyusun [NewTask] dari episode yang sudah diselesaikan linknya. Murni dan teruji.
 * HLS: unduh per segmen lalu gabung, hasil ".ts". Selain itu file biasa dengan ekstensi dari link.
 */
object EpisodeTaskBuilder {

    fun episodeId(input: EpisodeDownloadInput) = "${input.sourceKey}/${input.episodeRef}"

    fun seriesId(input: EpisodeDownloadInput) = "${input.sourceKey}/${input.seriesRef}"

    fun build(input: EpisodeDownloadInput): NewTask {
        val hls = input.kind == StreamKind.HLS
        val path = input.mediaUrl.substringBefore('#').substringBefore('?')
        return NewTask(
            episodeId = episodeId(input),
            seriesId = seriesId(input),
            seriesTitle = input.seriesTitle.ifBlank { "Tanpa judul" },
            episodeNumber = input.episodeNumber,
            episodeTitle = input.episodeName.takeIf { it.isNotBlank() },
            coverUrl = input.coverUrl,
            sourceName = input.sourceName,
            type = if (hls) DownloadType.HLS_MEDIA else DownloadType.HTTP_RANGE,
            mediaUrl = input.mediaUrl,
            headers = input.headers,
            videoVariantId = input.quality,
            outputExtension = if (hls) "ts" else TestTaskBuilder.extensionOf(path),
        )
    }
}
