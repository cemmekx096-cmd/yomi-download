package id.yomi.app.contract

import kotlinx.coroutines.flow.StateFlow

/**
 * Pengaturan app. Memakai satu fungsi update bertipe lambda, jadi menambah field baru
 * di AppSettings tidak mengubah interface ini.
 */
interface SettingsRepository {
    val settings: StateFlow<AppSettings>

    suspend fun update(transform: (AppSettings) -> AppSettings)
}
