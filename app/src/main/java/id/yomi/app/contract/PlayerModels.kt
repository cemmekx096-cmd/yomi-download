package id.yomi.app.contract

enum class AspectMode { FIT, CROP, STRETCH }

enum class PlayerPhase { IDLE, LOADING, READY, ENDED, ERROR }

enum class SubtitleFont { SANS_SERIF, SERIF, MONOSPACE }

/** Satu jenis tepi per pilihan. Kombinasi garis tepi + bayangan tidak tersedia. */
enum class SubtitleEdge { NONE, OUTLINE, DROP_SHADOW, RAISED, DEPRESSED }

/** Satu opsi di lembar Suara, Subtitel, atau Kualitas. */
data class TrackOption(
    val id: String,
    val label: String,
    val languageTag: String? = null,
    /** True untuk track yang ditambahkan pengguna (file atau link). */
    val isExternal: Boolean = false,
)

/** Daftar dan pilihan track. selected null berarti Otomatis (video) atau Matikan (audio dan subtitle). */
data class TrackLists(
    val video: List<TrackOption> = emptyList(),
    val audio: List<TrackOption> = emptyList(),
    val subtitles: List<TrackOption> = emptyList(),
    val selectedVideoId: String? = null,
    val selectedAudioId: String? = null,
    val selectedSubtitleId: String? = null,
    /** True bila opsi "Otomatis" tersedia di lembar Kualitas. */
    val isAdaptive: Boolean = false,
)

data class PlayerError(
    val message: String,
    val canRetry: Boolean,
)

/** Keadaan player yang diamati UI. */
data class PlayerState(
    val phase: PlayerPhase = PlayerPhase.IDLE,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1.0f,
    val title: String = "",
    val episodeLabel: String = "",
    val tracks: TrackLists = TrackLists(),
    val aspect: AspectMode = AspectMode.FIT,
    /** True bila memutar file lokal (ikon kualitas dan kecepatan internet disembunyikan). */
    val isLocalFile: Boolean = false,
    /** Perkiraan kecepatan internet. Null bila tidak streaming. */
    val bandwidthBps: Long? = null,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val subtitleDelayMs: Long = 0,
    val audioDelayMs: Long = 0,
    val error: PlayerError? = null,
)

/** Isi lembar Info pemutaran. */
data class PlaybackStats(
    val videoInfo: String? = null,
    val audioInfo: String? = null,
    val subtitleInfo: String? = null,
    val decoderName: String? = null,
    val bandwidthBps: Long? = null,
    val bufferAheadMs: Long = 0,
    val droppedFrames: Int = 0,
)

data class PlaybackRequest(
    val episodeId: EpisodeId,
    /** Null = lanjut dari posisi tersimpan. */
    val startPositionMs: Long? = null,
)

sealed interface ExternalTrackSource {
    /** Berkas dari pemilih berkas (URI). */
    data class File(val uri: String) : ExternalTrackSource
    /** Link langsung. */
    data class Link(val url: String) : ExternalTrackSource
}

/** Gaya subtitle global (disimpan di pengaturan). Warna dalam format ARGB. */
data class SubtitleStyle(
    val textSizeFraction: Float = 0.0533f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val font: SubtitleFont = SubtitleFont.SANS_SERIF,
    val textColorArgb: Long = 0xFFFFFFFF,
    val backgroundColorArgb: Long = 0x00000000,
    val edge: SubtitleEdge = SubtitleEdge.OUTLINE,
    val edgeColorArgb: Long = 0xFF000000,
    /** Margin bawah sebagai pecahan tinggi layar. */
    val bottomPaddingFraction: Float = 0.08f,
)

/** Filter video per sesi putar. Nilai -100..100, 0 = normal. Gamma termasuk fitur sulit (boleh diabaikan). */
data class VideoFilters(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val hue: Int = 0,
    val gamma: Int = 0,
)
