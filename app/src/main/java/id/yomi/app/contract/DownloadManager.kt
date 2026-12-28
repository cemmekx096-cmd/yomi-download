package id.yomi.app.contract

import kotlinx.coroutines.flow.Flow

/**
 * Satu-satunya pintu UI ke Downloader.
 *
 * Aturan Mode penyamaran: unduhan tidak dicatat di daftar Selesai bila AppSettings.incognito aktif
 * (file tetap tersimpan di folder). Implementasi yang menangani, UI tidak bercabang.
 */
interface DownloadManager {
    /** Opsi kualitas, audio, subtitle, dan format untuk dialog Unduh. */
    suspend fun options(episodeId: EpisodeId): DownloadOptions

    suspend fun enqueue(requests: List<DownloadRequest>): List<TaskId>

    suspend fun pause(id: TaskId)
    suspend fun resume(id: TaskId)
    suspend fun retry(id: TaskId)
    /**
     * Ditambah 28 Des 2026: untuk tugas yang dijeda menunggu keputusan ([TaskState.skipLabel] tidak null),
     * buang audio/subtitle yang bermasalah lalu lanjutkan. Tidak berbuat apa-apa bila tugas tidak menunggu keputusan.
     */
    suspend fun continueWithoutTrack(id: TaskId) {}
    /** Hentikan dan hapus semua file yang sudah terunduh, lalu keluarkan dari antrean. */
    suspend fun cancel(id: TaskId)
    suspend fun cancelAllForSeries(seriesId: SeriesId)
    suspend fun moveUp(id: TaskId)
    suspend fun moveDown(id: TaskId)
    suspend fun pauseAll()
    suspend fun resumeAll()
    suspend fun cancelAll()

    /** Tab Antrean: satu daftar urut antrean. */
    fun observeQueue(): Flow<List<TaskState>>

    /** Tab Selesai: dikelompokkan per tanggal selesai. */
    fun observeCompleted(): Flow<List<DatedGroup<CompletedDownload>>>

    /** Lembar Info. Null bila task sudah tidak ada. */
    fun observeDetail(id: TaskId): Flow<TaskDetail?>

    /** Hapus dari daftar Selesai saja (file tetap). */
    suspend fun removeFromCompleted(ids: Set<TaskId>)
    /** Hapus file video juga. */
    suspend fun deleteFiles(ids: Set<TaskId>)
    suspend fun clearCompleted()
    /** Dari halaman anime: hapus file unduhan satu episode. */
    suspend fun deleteEpisodeDownload(episodeId: EpisodeId)
}
