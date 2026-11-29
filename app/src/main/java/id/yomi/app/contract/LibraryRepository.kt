package id.yomi.app.contract

import kotlinx.coroutines.flow.Flow

/** Pencarian di dalam tab Home (teks) dan klik genre (genre). */
data class LibraryQuery(
    val text: String? = null,
    val genre: String? = null,
)

/**
 * Pustaka milik pengguna: Disukai, anime lokal, unduhan, Diperbarui, Riwayat, status tonton.
 *
 * Aturan Mode penyamaran: bila AppSettings.incognito aktif, implementasi TIDAK mencatat Riwayat,
 * TIDAK menyimpan posisi tonton, dan TIDAK menandai episode ditonton. UI tidak perlu bercabang.
 */
interface LibraryRepository {
    // --- Home ---
    fun favorites(query: LibraryQuery = LibraryQuery()): Flow<List<SeriesSummary>>
    fun localSeries(query: LibraryQuery = LibraryQuery()): Flow<List<SeriesSummary>>
    /** Anime dengan minimal satu episode terunduh, disukai atau tidak. */
    fun downloadedSeries(query: LibraryQuery = LibraryQuery()): Flow<List<SeriesSummary>>

    // --- Diperbarui dan Riwayat ---
    fun updates(): Flow<List<DatedGroup<SeriesSummary>>>
    suspend fun checkUpdates()
    fun history(): Flow<List<DatedGroup<SeriesSummary>>>
    suspend fun removeFromHistory(ids: Set<SeriesId>)
    suspend fun clearHistory()

    // --- Halaman anime ---
    fun observeSeries(id: SeriesId): Flow<Series?>
    fun observeEpisodes(id: SeriesId, options: EpisodeListOptions = EpisodeListOptions()): Flow<List<Episode>>
    /** Ambil ulang detail dan daftar episode dari sumber. */
    suspend fun refresh(id: SeriesId)
    suspend fun setFavorite(id: SeriesId, favorite: Boolean)
    suspend fun markWatched(episodeIds: Set<EpisodeId>, watched: Boolean)
    /** Tombol "tandai sebelumnya" (hanya satu episode terpilih). */
    suspend fun markPreviousWatched(episodeId: EpisodeId)
    /** Tombol "tandai sesudahnya" (hanya satu episode terpilih). */
    suspend fun markFollowingWatched(episodeId: EpisodeId)
    suspend fun setBookmarked(episodeIds: Set<EpisodeId>, bookmarked: Boolean)
    /** Menentukan label dan tujuan tombol play melayang (Mulai, Lanjut, Tonton ulang). */
    suspend fun resumeTarget(seriesId: SeriesId): ResumeTarget

    // --- Pemutaran ---
    suspend fun savePosition(episodeId: EpisodeId, positionMs: Long, durationMs: Long)
}
