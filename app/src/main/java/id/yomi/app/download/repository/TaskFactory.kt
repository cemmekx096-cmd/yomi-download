// app/src/main/java/id/yomi/app/download/repository/TaskFactory.kt
package id.yomi.app.download.repository

import id.yomi.app.download.db.HeaderCodec
import id.yomi.app.download.db.StringListCodec
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.storage.FileNameSanitizer
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.storage.StoragePaths
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec

/**
 * Permintaan membuat satu task unduhan, sudah berupa nilai biasa (belum bentuk database).
 * Dibuat oleh DownloadManager dari DownloadRequest kontrak dan hasil MediaResolution.
 */
data class NewTask(
    val episodeId: String,
    val seriesId: String,
    val seriesTitle: String,
    val episodeNumber: Float?,
    val episodeTitle: String?,
    val coverUrl: String? = null,
    val sourceName: String? = null,
    val providerId: String? = null,
    val providerName: String? = null,
    val type: DownloadType,
    val mediaUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val videoVariantId: String? = null,
    val audioIds: List<String> = emptyList(),
    val subtitleIds: List<String> = emptyList(),
    /** Audio dan/atau subtitle yang diunduh bersama video (maksimal satu per jenis). Tanpa VIDEO. */
    val extraTracks: List<TrackSpec> = emptyList(),
    /** Ekstensi hasil akhir, contoh "mp4", "mkv", "ts". */
    val outputExtension: String,
    /** Null berarti pakai Lokasi penyimpanan di pengaturan. */
    val destinationRootUri: String? = null,
    val linkExpiresAtMillis: Long? = null,
    /** False untuk Mode penyamaran: unduhan tidak dicatat di daftar Selesai. */
    val recordInHistory: Boolean = true,
    /** False berarti task dibuat dalam keadaan PAUSED (sakelar "Mulai unduh" dimatikan). */
    val startImmediately: Boolean = true,
)

/** Mengubah [NewTask] menjadi baris database. Murni dan teruji; tidak menyentuh database. */
object TaskFactory {

    /**
     * Membuat entity siap di-insert. [paths] dari StoragePaths.planPaths, [queueOrder] dari QueueOrder.
     * tempDir sengaja kosong karena bergantung pada id; isi lewat [withTempDir] setelah insert.
     */
    fun build(
        newTask: NewTask,
        paths: StoragePaths.PlannedPaths,
        queueOrder: Long,
        nowMillis: Long,
    ): DownloadTaskEntity {
        require(newTask.episodeId.isNotBlank()) { "episodeId tidak boleh kosong" }
        require(newTask.seriesId.isNotBlank()) { "seriesId tidak boleh kosong" }
        require(newTask.mediaUrl.isNotBlank()) { "mediaUrl tidak boleh kosong" }
        require(newTask.extraTracks.none { it.kind == TrackKind.VIDEO }) { "extraTracks tidak boleh berisi video" }
        require(newTask.extraTracks.map { it.kind }.let { it.size == it.toSet().size }) {
            "extraTracks hanya boleh satu per jenis"
        }
        return DownloadTaskEntity(
            episodeId = newTask.episodeId,
            seriesId = newTask.seriesId,
            seriesTitle = newTask.seriesTitle,
            episodeLabel = StoragePaths.episodeLabel(newTask.episodeNumber, newTask.episodeTitle),
            episodeNumber = newTask.episodeNumber,
            episodeTitle = newTask.episodeTitle,
            coverUrl = newTask.coverUrl,
            sourceName = newTask.sourceName,
            providerId = newTask.providerId,
            providerName = newTask.providerName,
            type = newTask.type,
            mediaUrl = newTask.mediaUrl,
            headers = HeaderCodec.encode(newTask.headers),
            videoVariantId = newTask.videoVariantId,
            audioIds = StringListCodec.encode(newTask.audioIds),
            subtitleIds = StringListCodec.encode(newTask.subtitleIds),
            extraTracks = ExtraTrackCodec.encode(newTask.extraTracks),
            status = if (newTask.startImmediately) DownloadStatus.QUEUED else DownloadStatus.PAUSED,
            queueOrder = queueOrder,
            destinationRootUri = newTask.destinationRootUri,
            seriesFolder = paths.seriesFolder,
            fileName = paths.fileName,
            tempDir = "",
            outputExtension = FileNameSanitizer.sanitizeExtension(newTask.outputExtension),
            linkExpiresAtMillis = newTask.linkExpiresAtMillis,
            recordInHistory = newTask.recordInHistory,
            createdAtMillis = nowMillis,
            updatedAtMillis = nowMillis,
        )
    }

    /** Mengisi id dan folder sementara setelah insert memberi id. */
    fun withTempDir(task: DownloadTaskEntity, id: Long): DownloadTaskEntity =
        task.copy(id = id, tempDir = StoragePaths.tempDir(id))
}
