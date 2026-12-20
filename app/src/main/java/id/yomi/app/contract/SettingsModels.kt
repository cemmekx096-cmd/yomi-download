package id.yomi.app.contract

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Skema warna. DYNAMIC mengikuti wallpaper (Android 12 ke atas, cek ketersediaan). YOMI adalah bawaan
 * (biru ke ungu). Sisanya palet siap pakai bernama diri, jadi namanya tidak diterjemahkan.
 * Perubahan kontrak (Batch 2): menggantikan GREEN, ORANGE, PINK, TEAL dengan palet-palet di bawah.
 */
enum class ColorSchemeId {
    DYNAMIC,
    YOMI,
    COTTONCANDY,
    CLOUDFLARE,
    DOOM,
    GREEN_APPLE,
    LAVENDER,
    MATRIX,
    MIDNIGHT_DUSK,
    MOCHA,
    MONOCHROME,
    NORD,
    SAPPHIRE,
    TAKO,
    TEAL_TURQUOISE,
    TIDAL_WAVE,
    YIN_YANG,
    YOTSUBA,
}

enum class StartTab { HOME, BROWSE, UPDATES, DOWNLOADS, HISTORY }

enum class QualityPreference { AUTO, HIGHEST, LOWEST, LAST_USED }

enum class PlayerOrientation { SENSOR_LANDSCAPE, LANDSCAPE, FOLLOW_SYSTEM }

enum class DoubleTapAction { SEEK, PLAY_PAUSE }

enum class NetSpeedPosition { OFF, TOP_RIGHT, TOP_LEFT }

data class DisplaySettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorScheme: ColorSchemeId = ColorSchemeId.YOMI,
    val pureBlackDark: Boolean = false,
    /** Null = ikut sistem. */
    val appLanguageTag: String? = null,
    val startTab: StartTab = StartTab.HOME,
    /** Null = format bawaan sistem. */
    val dateFormat: String? = null,
    /** Tampilkan "Hari ini" alih-alih tanggal. */
    val relativeTimestamps: Boolean = true,
)

data class HomeSettings(
    /** Null = pembaruan otomatis mati. Contoh 6, 12, 24. Bawaan 6 jam (diubah dari null di Batch 61). */
    val autoUpdateEveryHours: Int? = 6,
    val showNewEpisodeBadge: Boolean = true,
    val refreshMetadataOnUpdate: Boolean = false,
)

data class DownloadSettings(
    val wifiOnly: Boolean = false,
    /** Kilobit per detik (bukan kilobyte). Null = tanpa batas. Engine mengonversi: kbps * 1000 / 8 byte per detik. */
    val speedLimitKbps: Int? = null,
    val maxConcurrentTasks: Int = 2,
    val connectionsPerFile: Int = 4,
    val hlsParallelSegments: Int = 8,
    /** Jumlah episode pada opsi "per N episode". */
    val episodesPerBatch: Int = 5,
    val defaultFormat: FileFormat = FileFormat.AUTO,
    val defaultQuality: QualityPreference = QualityPreference.HIGHEST,
    val autoDeleteAfterWatched: Boolean = false,
    val downloadNextWhileWatching: Boolean = false,
    /**
     * Ditambah 30 Nov 2026 (engine): resolusi target (tinggi piksel, contoh 720). Null = ikut
     * defaultQuality. Bila penyedia pertama tidak punya resolusi ini, engine mencoba penyedia berikutnya.
     */
    val preferredHeight: Int? = null,
    /** Ditambah 30 Nov 2026 (engine): urutan penyedia pilihan (providerId). Kosong = urutan dari sumber. */
    val preferredProviders: List<String> = emptyList(),
)

data class PlayerSettings(
    // Pemutaran
    val markWatchedAtPercent: Int = 80,
    val saveWatchPosition: Boolean = true,
    val orientation: PlayerOrientation = PlayerOrientation.SENSOR_LANDSCAPE,
    val autoPlayNext: Boolean = true,
    val rememberBrightness: Boolean = false,
    val rememberVolume: Boolean = false,
    val preciseSeek: Boolean = false,
    val pitchCorrection: Boolean = true,
    // Tampilan kontrol
    val drawIntoCutout: Boolean = true,
    val hideControlsOnOpen: Boolean = false,
    val volumeAsPercent: Boolean = true,
    val statusBarWithControls: Boolean = false,
    val reduceAnimations: Boolean = false,
    val controlsHideDelayMs: Int = 4000,
    val panelOpacityPercent: Int = 60,
    val showLoadingSpinner: Boolean = true,
    val netSpeedPosition: NetSpeedPosition = NetSpeedPosition.TOP_RIGHT,
    // Lewati intro
    val skipSeconds: Int = 85,
    val netflixStyleSkip: Boolean = true,
    val skipButtonTimeoutSec: Int = 5,
    // PiP
    val pipEnabled: Boolean = true,
    val autoPipOnLeave: Boolean = false,
    // Gestur
    val gesturesEnabled: Boolean = true,
    val swapVolumeBrightnessSides: Boolean = false,
    val horizontalSeekGesture: Boolean = true,
    val showSeekBarWhileSeeking: Boolean = false,
    val doubleTapSeconds: Int = 10,
    val doubleTapLeft: DoubleTapAction = DoubleTapAction.SEEK,
    val doubleTapCenter: DoubleTapAction = DoubleTapAction.PLAY_PAUSE,
    val doubleTapRight: DoubleTapAction = DoubleTapAction.SEEK,
    // Bahasa pilihan, berurutan (contoh ["id", "en"])
    val preferredSubtitleLanguages: List<String> = listOf("id"),
    val preferredAudioLanguages: List<String> = listOf("ja"),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    /** Nama paket pemutar eksternal. Null = selalu pakai pemutar internal. */
    val externalPlayerPackage: String? = null,
)

data class StorageSettings(
    /** URI folder Yomi pilihan pengguna. Null = belum dipilih. */
    val rootUri: String? = null,
    /** Null = cadangan otomatis mati. */
    val autoBackupEveryHours: Int? = 12,
    val keepBackups: Int = 5,
)

data class AdvancedSettings(
    val verboseLogging: Boolean = false,
    val defaultUserAgent: String? = null,
    /** Null = DNS sistem. */
    val dohProvider: String? = null,
)

data class AppSettings(
    val display: DisplaySettings = DisplaySettings(),
    val home: HomeSettings = HomeSettings(),
    val downloads: DownloadSettings = DownloadSettings(),
    val player: PlayerSettings = PlayerSettings(),
    val storage: StorageSettings = StorageSettings(),
    val advanced: AdvancedSettings = AdvancedSettings(),
    /** Mode penyamaran: tidak mencatat Riwayat, posisi, tanda ditonton, dan catatan unduhan. */
    val incognito: Boolean = false,
)
