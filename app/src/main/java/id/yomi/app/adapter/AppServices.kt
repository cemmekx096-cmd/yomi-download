// app/src/main/java/id/yomi/app/adapter/AppServices.kt
package id.yomi.app.adapter

import id.yomi.app.contract.BackupService
import id.yomi.app.contract.DownloadManager
import id.yomi.app.contract.LibraryRepository
import id.yomi.app.contract.PlayerController
import id.yomi.app.contract.SettingsRepository
import id.yomi.app.contract.SourceRepository
import id.yomi.app.contract.StatsRepository
import id.yomi.app.contract.StorageService
import id.yomi.app.contract.YomiServices

/**
 * Satu pintu layanan untuk UI baru. Pustaka, pengaturan, dan statistik sudah nyata; sumber, unduhan,
 * penyimpanan, pencadangan, dan pemutar disambung bertahap (sementara [NotWired*]).
 */
class AppServices(
    override val library: LibraryRepository,
    override val settings: SettingsRepository,
    override val stats: StatsRepository,
    override val sources: SourceRepository = NotWiredSources(),
    override val downloads: DownloadManager = NotWiredDownloads(),
    override val storage: StorageService = NotWiredStorage(),
    override val backup: BackupService = NotWiredBackup(),
) : YomiServices {
    override fun createPlayer(): PlayerController = NotWiredPlayer()
}
