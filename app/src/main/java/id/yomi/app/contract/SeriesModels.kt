package id.yomi.app.contract

enum class SeriesOrigin { SOURCE, LOCAL }

/** UNKNOWN berarti baris Status disembunyikan di halaman anime. */
enum class SeriesStatus { UNKNOWN, ONGOING, COMPLETED, ON_HIATUS }

/** Lencana di poster. Aturan tampilan ada di README kontrak. */
data class PosterBadges(
    val isFavorite: Boolean = false,
    /** Jumlah episode baru. Hanya dihitung untuk anime yang disukai. 0 = sembunyikan. */
    val newEpisodeCount: Int = 0,
    /** floor(episode ditonton / total episode x 100). 0 = sembunyikan. */
    val watchedPercent: Int = 0,
    /** True bila semua episode sudah ditonton. */
    val isCompleted: Boolean = false,
    /** Dipakai teks "N ep" di Home > Unduhan. */
    val downloadedEpisodeCount: Int = 0,
)

/** Data minimal untuk kartu poster di grid atau daftar. */
data class SeriesSummary(
    val id: SeriesId,
    /** Null untuk anime lokal. */
    val sourceId: SourceId?,
    val title: String,
    val coverUrl: String?,
    /** Contoh genre atau studio, dipakai mode daftar Detail. */
    val subtitle: String? = null,
    val genres: List<String> = emptyList(),
    val badges: PosterBadges = PosterBadges(),
)

/** Detail dari sumber, tanpa status milik pengguna. Dipakai sisi engine. */
data class SeriesInfo(
    val id: SeriesId,
    val sourceId: SourceId,
    val title: String,
    val coverUrl: String?,
    val description: String?,
    val genres: List<String>,
    val status: SeriesStatus,
    val languageTag: String?,
    val languageLabel: String?,
    val totalEpisodes: Int,
)

/** Detail gabungan (data sumber + status pengguna) untuk halaman anime. */
data class Series(
    val id: SeriesId,
    val origin: SeriesOrigin,
    val sourceId: SourceId?,
    val sourceName: String?,
    val title: String,
    val coverUrl: String?,
    val description: String?,
    val genres: List<String>,
    val status: SeriesStatus,
    val languageTag: String?,
    val languageLabel: String?,
    val totalEpisodes: Int,
    val isFavorite: Boolean,
    /** Nama folder di penyimpanan (untuk unduhan dan anime lokal). */
    val folderName: String?,
)
