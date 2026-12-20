// app/src/main/java/id/yomi/app/adapter/NotWired.kt
package id.yomi.app.adapter

import id.yomi.app.contract.BackupInfo
import id.yomi.app.contract.BackupService
import id.yomi.app.contract.BrowseQuery
import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DownloadManager
import id.yomi.app.contract.DownloadOptions
import id.yomi.app.contract.DownloadRequest
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.ExternalTrackSource
import id.yomi.app.contract.MediaResolution
import id.yomi.app.contract.PageResult
import id.yomi.app.contract.PlaybackRequest
import id.yomi.app.contract.PlaybackStats
import id.yomi.app.contract.PlayerController
import id.yomi.app.contract.PlayerState
import id.yomi.app.contract.ReindexResult
import id.yomi.app.contract.RemoteEpisode
import id.yomi.app.contract.RestoreMode
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceCapabilities
import id.yomi.app.contract.SourceId
import id.yomi.app.contract.SourceInfo
import id.yomi.app.contract.SourceRepository
import id.yomi.app.contract.SourceSettings
import id.yomi.app.contract.StorageService
import id.yomi.app.contract.StorageUsage
import id.yomi.app.contract.SubtitleStyle
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.contract.TrackOption
import id.yomi.app.contract.VideoFilters
import id.yomi.app.contract.AspectMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

/** Dilempar bila UI memanggil bagian kontrak yang belum disambung ke mesin Yomi. */
class NotWiredException(feature: String) : UnsupportedOperationException("Belum disambung ke mesin: $feature")

internal fun notWired(feature: String): Nothing = throw NotWiredException(feature)

/**
 * Pengelola unduhan sementara: antrean selalu kosong (lencana 0), semua aksi belum disambung.
 * Diganti penyambung sungguhan di batch Unduhan.
 */
class NotWiredDownloads : DownloadManager {
    override suspend fun options(episodeId: EpisodeId): DownloadOptions = notWired("downloads.options")
    override suspend fun enqueue(requests: List<DownloadRequest>): List<TaskId> = notWired("downloads.enqueue")
    override suspend fun pause(id: TaskId): Unit = notWired("downloads.pause")
    override suspend fun resume(id: TaskId): Unit = notWired("downloads.resume")
    override suspend fun retry(id: TaskId): Unit = notWired("downloads.retry")
    override suspend fun cancel(id: TaskId): Unit = notWired("downloads.cancel")
    override suspend fun cancelAllForSeries(seriesId: SeriesId): Unit = notWired("downloads.cancelAllForSeries")
    override suspend fun moveUp(id: TaskId): Unit = notWired("downloads.moveUp")
    override suspend fun moveDown(id: TaskId): Unit = notWired("downloads.moveDown")
    override suspend fun pauseAll(): Unit = notWired("downloads.pauseAll")
    override suspend fun resumeAll(): Unit = notWired("downloads.resumeAll")
    override suspend fun cancelAll(): Unit = notWired("downloads.cancelAll")
    override fun observeQueue(): Flow<List<TaskState>> = flowOf(emptyList())
    override fun observeCompleted(): Flow<List<DatedGroup<CompletedDownload>>> = flowOf(emptyList())
    override fun observeDetail(id: TaskId): Flow<TaskDetail?> = flowOf(null)
    override suspend fun removeFromCompleted(ids: Set<TaskId>): Unit = notWired("downloads.removeFromCompleted")
    override suspend fun deleteFiles(ids: Set<TaskId>): Unit = notWired("downloads.deleteFiles")
    override suspend fun clearCompleted(): Unit = notWired("downloads.clearCompleted")
    override suspend fun deleteEpisodeDownload(episodeId: EpisodeId): Unit = notWired("downloads.deleteEpisodeDownload")
}

/** Repositori sumber sementara: belum disambung. */
class NotWiredSources : SourceRepository {
    override suspend fun sources(): List<SourceInfo> = notWired("sources.sources")
    override suspend fun capabilities(sourceId: SourceId): SourceCapabilities = notWired("sources.capabilities")
    override suspend fun browse(sourceId: SourceId, query: BrowseQuery, page: Int): PageResult<SeriesSummary> = notWired("sources.browse")
    override suspend fun random(sourceId: SourceId): SeriesId? = notWired("sources.random")
    override suspend fun alternatives(seriesId: SeriesId): List<SeriesSummary> = notWired("sources.alternatives")
    override fun defaultQuery(sourceId: SourceId): Flow<BrowseQuery> = notWired("sources.defaultQuery")
    override suspend fun saveDefaultQuery(sourceId: SourceId, query: BrowseQuery): Unit = notWired("sources.saveDefaultQuery")
    override fun settings(sourceId: SourceId): Flow<SourceSettings> = notWired("sources.settings")
    override suspend fun updateSettings(sourceId: SourceId, settings: SourceSettings): Unit = notWired("sources.updateSettings")
    override suspend fun clearCookies(sourceId: SourceId): Unit = notWired("sources.clearCookies")
    override suspend fun seriesInfo(seriesId: SeriesId): SeriesInfo = notWired("sources.seriesInfo")
    override suspend fun remoteEpisodes(seriesId: SeriesId): List<RemoteEpisode> = notWired("sources.remoteEpisodes")
    override suspend fun resolveMedia(episodeId: EpisodeId): MediaResolution = notWired("sources.resolveMedia")
}

/** Penyimpanan sementara: belum disambung. */
class NotWiredStorage : StorageService {
    override val rootUri: Flow<String?> = flowOf(null)
    override suspend fun setRoot(uri: String): Result<Unit> = notWired("storage.setRoot")
    override suspend fun usage(): StorageUsage = notWired("storage.usage")
    override suspend fun clearCache(): Long = notWired("storage.clearCache")
    override suspend fun reindexDownloads(): ReindexResult = notWired("storage.reindexDownloads")
    override suspend fun scanLocal(): Int = notWired("storage.scanLocal")
}

/** Pencadangan sementara: belum ada. */
class NotWiredBackup : BackupService {
    override suspend fun create(destinationUri: String?, password: CharArray?): Result<BackupInfo> = notWired("backup.create")
    override suspend fun inspect(uri: String, password: CharArray?): Result<BackupInfo> = notWired("backup.inspect")
    override suspend fun restore(uri: String, mode: RestoreMode, password: CharArray?): Result<Unit> = notWired("backup.restore")
    override suspend fun lastAutoBackup(): BackupInfo? = null
    override suspend fun exportFavorites(destinationUri: String): Result<Unit> = notWired("backup.exportFavorites")
}

/** Pemutar sementara: belum disambung. Semua pemanggilan dilempar sebagai [NotWiredException]. */
class NotWiredPlayer : PlayerController {
    override val state: StateFlow<PlayerState> get() = notWired("player.state")
    override val stats: StateFlow<PlaybackStats> get() = notWired("player.stats")
    override fun attachSurface(surface: Any?): Unit = notWired("player.attachSurface")
    override suspend fun load(request: PlaybackRequest): Unit = notWired("player.load")
    override fun play(): Unit = notWired("player.play")
    override fun pause(): Unit = notWired("player.pause")
    override fun seekTo(positionMs: Long): Unit = notWired("player.seekTo")
    override fun seekBy(deltaMs: Long): Unit = notWired("player.seekBy")
    override fun setSpeed(speed: Float): Unit = notWired("player.setSpeed")
    override fun next(): Unit = notWired("player.next")
    override fun previous(): Unit = notWired("player.previous")
    override fun selectVideo(id: String?): Unit = notWired("player.selectVideo")
    override fun selectAudio(id: String?): Unit = notWired("player.selectAudio")
    override fun selectSubtitle(id: String?): Unit = notWired("player.selectSubtitle")
    override suspend fun addExternalSubtitle(source: ExternalTrackSource): Result<TrackOption> = notWired("player.addExternalSubtitle")
    override suspend fun addExternalAudio(source: ExternalTrackSource): Result<TrackOption> = notWired("player.addExternalAudio")
    override fun removeExternalTrack(id: String): Unit = notWired("player.removeExternalTrack")
    override fun setSubtitleDelay(ms: Long): Unit = notWired("player.setSubtitleDelay")
    override fun setAudioDelay(ms: Long): Unit = notWired("player.setAudioDelay")
    override fun setAspect(mode: AspectMode): Unit = notWired("player.setAspect")
    override fun setSubtitleStyle(style: SubtitleStyle): Unit = notWired("player.setSubtitleStyle")
    override fun setVideoFilters(filters: VideoFilters): Unit = notWired("player.setVideoFilters")
    override fun setSleepTimer(minutes: Int?): Unit = notWired("player.setSleepTimer")
    override fun enterPictureInPicture(): Unit = notWired("player.enterPictureInPicture")
    override fun release(): Unit = Unit
}
