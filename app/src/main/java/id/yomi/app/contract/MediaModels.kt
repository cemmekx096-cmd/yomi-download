package id.yomi.app.contract

enum class StreamKind { HLS, PROGRESSIVE }

/** Satu pilihan kualitas video. */
data class VideoVariant(
    val id: String,
    /** Contoh "1080p". */
    val label: String,
    val height: Int?,
    val bitrateBps: Long?,
    val url: String,
    val kind: StreamKind,
    /**
     * Ditambah 30 Nov 2026 (engine): id penyedia video, contoh "doodstream", "drive", "rumble".
     * Null bila sumber hanya punya satu penyedia (contoh KissKH). Dipakai logika pilih penyedia dan fallback.
     */
    val providerId: String? = null,
    /** Ditambah 30 Nov 2026 (engine): nama penyedia untuk ditampilkan. */
    val providerName: String? = null,
)

data class AudioVariant(
    val id: String,
    val label: String,
    val languageTag: String?,
    /** Null bila audio sudah menyatu di dalam video. */
    val url: String?,
)

data class SubtitleVariant(
    val id: String,
    val label: String,
    val languageTag: String?,
    val url: String,
    val mimeType: String?,
)

/**
 * Hasil memetakan satu episode ke link yang bisa diputar atau diunduh.
 * Dipakai sisi engine (Player dan Downloader), bukan langsung oleh UI.
 */
data class MediaResolution(
    val episodeId: EpisodeId,
    val variants: List<VideoVariant>,
    /** True bila ada opsi "Otomatis" (master HLS adaptif). */
    val isAdaptive: Boolean,
    val audios: List<AudioVariant>,
    val subtitles: List<SubtitleVariant>,
    /** Header yang wajib dikirim (Referer, User-Agent, token). */
    val headers: Map<String, String>,
    /** Kapan link kedaluwarsa (null bila tidak diketahui). */
    val expiresAtMillis: Long?,
)
