package id.yomi.app.contract

enum class EpisodeDownloadState { NONE, QUEUED, DOWNLOADING, PAUSED, MERGING, COMPLETED, FAILED }

enum class EpisodeSort { SOURCE, NUMBER, UPLOAD_DATE, ALPHABETICAL }

enum class EpisodeDisplay { TITLE, NUMBER }

/** Data episode dari sumber, tanpa status milik pengguna. Dipakai sisi engine. */
data class RemoteEpisode(
    val id: EpisodeId,
    val seriesId: SeriesId,
    /** Float agar mendukung nomor seperti 5.5. */
    val number: Float,
    val title: String?,
    val uploadedAtMillis: Long?,
    val summary: String?,
    val thumbnailUrl: String?,
)

/** Episode gabungan (data sumber + status pengguna + status unduhan) untuk UI. */
data class Episode(
    val id: EpisodeId,
    val seriesId: SeriesId,
    val number: Float,
    val title: String?,
    val uploadedAtMillis: Long?,
    val summary: String?,
    val thumbnailUrl: String?,
    val isWatched: Boolean,
    val isBookmarked: Boolean,
    /** 0 bila belum ditonton. Dipakai label "Progres: 24:15/1:00:14". */
    val watchedPositionMs: Long,
    val durationMs: Long?,
    val downloadState: EpisodeDownloadState,
    /** 0..100, bermakna saat DOWNLOADING atau PAUSED. */
    val downloadPercent: Int,
    /** Terisi bila downloadState == COMPLETED. */
    val localUri: String?,
)

/** Pilihan sheet Filter, Urutkan, dan Tampilan di halaman anime. */
data class EpisodeListOptions(
    val filterDownloaded: Boolean = false,
    val filterUnwatched: Boolean = false,
    val filterBookmarked: Boolean = false,
    val sortBy: EpisodeSort = EpisodeSort.SOURCE,
    /** Bawaan false: Episode 1 di atas. */
    val descending: Boolean = false,
    val displayMode: EpisodeDisplay = EpisodeDisplay.TITLE,
    val showThumbnail: Boolean = true,
    val showSummary: Boolean = true,
)
