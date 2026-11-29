package id.yomi.app.contract

import kotlinx.coroutines.flow.Flow

data class SourceInfo(
    val id: SourceId,
    val name: String,
    val iconUrl: String?,
    val languageTag: String?,
    val isEnabled: Boolean,
)

data class SortOption(val id: String, val label: String)

data class FilterOption(val id: String, val label: String)

/** Pengaturan sumber yang boleh ditampilkan UI. */
data class SourceSettingSupport(
    val domain: Boolean = false,
    val userAgent: Boolean = false,
    val cookies: Boolean = false,
)

/**
 * Kemampuan sebuah sumber. UI hanya menampilkan opsi yang ada di sini
 * (urutan, filter, pengaturan). Daftar kosong berarti opsi itu disembunyikan.
 */
data class SourceCapabilities(
    val sortOptions: List<SortOption>,
    val languages: List<FilterOption> = emptyList(),
    val genres: List<FilterOption> = emptyList(),
    val supportsExcludeGenres: Boolean = false,
    val types: List<FilterOption> = emptyList(),
    val statuses: List<FilterOption> = emptyList(),
    val supportsSearch: Boolean = true,
    val supportsRandom: Boolean = true,
    val supportsAlternatives: Boolean = true,
    val settings: SourceSettingSupport = SourceSettingSupport(),
)

/** Nilai pengaturan sumber. Aktifkan sumber, perlambat unduhan, dan batas koneksi selalu tersedia. */
data class SourceSettings(
    val enabled: Boolean = true,
    val domain: String? = null,
    val userAgent: String? = null,
    val slowDownloads: Boolean = false,
    val maxConnections: Int = 4,
)

data class BrowseQuery(
    val sortId: String? = null,
    val languageId: String? = null,
    val includeGenreIds: Set<String> = emptySet(),
    val excludeGenreIds: Set<String> = emptySet(),
    val typeIds: Set<String> = emptySet(),
    val statusIds: Set<String> = emptySet(),
    val text: String? = null,
) {
    /** Filter selain urutan dan teks pencarian. Dipakai untuk "Atur ulang filter" dan titik penanda. */
    val hasActiveFilters: Boolean
        get() = languageId != null ||
            includeGenreIds.isNotEmpty() ||
            excludeGenreIds.isNotEmpty() ||
            typeIds.isNotEmpty() ||
            statusIds.isNotEmpty()
}

/** Akses ke sumber (API). Satu implementasi per sumber, digabung oleh repository ini. */
interface SourceRepository {
    suspend fun sources(): List<SourceInfo>
    suspend fun capabilities(sourceId: SourceId): SourceCapabilities

    suspend fun browse(sourceId: SourceId, query: BrowseQuery, page: Int): PageResult<SeriesSummary>

    /** Judul acak dari sumber, untuk tombol rekomendasi (dadu). Null bila tidak didukung. */
    suspend fun random(sourceId: SourceId): SeriesId?

    /** Cari judul yang sama di sumber lain (menu Alternatif). */
    suspend fun alternatives(seriesId: SeriesId): List<SeriesSummary>

    /** Filter default sumber (tombol Simpan di lembar filter). */
    fun defaultQuery(sourceId: SourceId): Flow<BrowseQuery>
    suspend fun saveDefaultQuery(sourceId: SourceId, query: BrowseQuery)

    fun settings(sourceId: SourceId): Flow<SourceSettings>
    suspend fun updateSettings(sourceId: SourceId, settings: SourceSettings)
    suspend fun clearCookies(sourceId: SourceId)

    // --- Dipakai sisi engine (LibraryRepository, Player, Downloader), bukan langsung oleh UI ---
    suspend fun seriesInfo(seriesId: SeriesId): SeriesInfo
    suspend fun remoteEpisodes(seriesId: SeriesId): List<RemoteEpisode>
    suspend fun resolveMedia(episodeId: EpisodeId): MediaResolution
}
