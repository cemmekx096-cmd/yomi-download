package id.yomi.app.contract

/**
 * Titik penghubung tunggal antara UI dan engine.
 * Yomi menyediakan implementasi nyata, APK UI (branch ui) menyediakan FakeServices.
 * UI hanya mengenal interface ini, tidak pernah Room, OkHttp, atau ExoPlayer.
 */
interface YomiServices {
    val sources: SourceRepository
    val library: LibraryRepository
    val downloads: DownloadManager
    val settings: SettingsRepository
    val storage: StorageService
    val stats: StatsRepository
    val backup: BackupService

    /** Membuat satu player untuk satu layar putar. Panggil release() saat layar ditutup. */
    fun createPlayer(): PlayerController
}
