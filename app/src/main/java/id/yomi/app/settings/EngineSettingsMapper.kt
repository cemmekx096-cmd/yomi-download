// app/src/main/java/id/yomi/app/settings/EngineSettingsMapper.kt
package id.yomi.app.settings

import id.yomi.app.contract.DownloadSettings
import id.yomi.app.download.manager.EngineSettings

/** Memetakan pengaturan unduhan pengguna ke pengaturan mesin; bagian mesin lain (batas per host) dipertahankan. */
object EngineSettingsMapper {
    fun from(d: DownloadSettings, current: EngineSettings): EngineSettings = current.copy(
        maxConcurrentTasks = d.maxConcurrentTasks,
        connectionsPerFile = d.connectionsPerFile,
        speedLimitKbps = d.speedLimitKbps,
    )
}
