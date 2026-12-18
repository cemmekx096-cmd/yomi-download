// app/src/main/java/id/yomi/app/settings/GeneralSettingsCodec.kt
package id.yomi.app.settings

import id.yomi.app.contract.AdvancedSettings
import id.yomi.app.contract.ColorSchemeId
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.HomeSettings
import id.yomi.app.contract.StartTab
import id.yomi.app.contract.StorageSettings
import id.yomi.app.contract.ThemeMode

/** Pengaturan tampilan, beranda, penyimpanan, dan lanjutan <-> peta teks. */
internal object GeneralSettingsCodec {

    fun encodeDisplay(s: DisplaySettings, w: KvWriter) {
        w.put("display.themeMode", s.themeMode)
        w.put("display.colorScheme", s.colorScheme)
        w.put("display.pureBlackDark", s.pureBlackDark)
        w.putString("display.appLanguageTag", s.appLanguageTag)
        w.put("display.startTab", s.startTab)
        w.putString("display.dateFormat", s.dateFormat)
        w.put("display.relativeTimestamps", s.relativeTimestamps)
    }

    fun decodeDisplay(r: KvReader): DisplaySettings {
        val d = DisplaySettings()
        return DisplaySettings(
            themeMode = r.enum("display.themeMode", d.themeMode),
            colorScheme = r.enum("display.colorScheme", d.colorScheme),
            pureBlackDark = r.bool("display.pureBlackDark", d.pureBlackDark),
            appLanguageTag = r.stringOrNull("display.appLanguageTag", d.appLanguageTag),
            startTab = r.enum("display.startTab", d.startTab),
            dateFormat = r.stringOrNull("display.dateFormat", d.dateFormat),
            relativeTimestamps = r.bool("display.relativeTimestamps", d.relativeTimestamps),
        )
    }

    fun encodeHome(s: HomeSettings, w: KvWriter) {
        w.putInt("home.autoUpdateEveryHours", s.autoUpdateEveryHours)
        w.put("home.showNewEpisodeBadge", s.showNewEpisodeBadge)
        w.put("home.refreshMetadataOnUpdate", s.refreshMetadataOnUpdate)
    }

    fun decodeHome(r: KvReader): HomeSettings {
        val d = HomeSettings()
        return HomeSettings(
            autoUpdateEveryHours = r.intOrNull("home.autoUpdateEveryHours", d.autoUpdateEveryHours, 1..168),
            showNewEpisodeBadge = r.bool("home.showNewEpisodeBadge", d.showNewEpisodeBadge),
            refreshMetadataOnUpdate = r.bool("home.refreshMetadataOnUpdate", d.refreshMetadataOnUpdate),
        )
    }

    fun encodeStorage(s: StorageSettings, w: KvWriter) {
        w.putString("storage.rootUri", s.rootUri)
        w.putInt("storage.autoBackupEveryHours", s.autoBackupEveryHours)
        w.put("storage.keepBackups", s.keepBackups)
    }

    fun decodeStorage(r: KvReader): StorageSettings {
        val d = StorageSettings()
        return StorageSettings(
            rootUri = r.stringOrNull("storage.rootUri", d.rootUri),
            autoBackupEveryHours = r.intOrNull("storage.autoBackupEveryHours", d.autoBackupEveryHours, 1..720),
            keepBackups = r.int("storage.keepBackups", d.keepBackups, 1..50),
        )
    }

    fun encodeAdvanced(s: AdvancedSettings, w: KvWriter) {
        w.put("advanced.verboseLogging", s.verboseLogging)
        w.putString("advanced.defaultUserAgent", s.defaultUserAgent)
        w.putString("advanced.dohProvider", s.dohProvider)
    }

    fun decodeAdvanced(r: KvReader): AdvancedSettings {
        val d = AdvancedSettings()
        return AdvancedSettings(
            verboseLogging = r.bool("advanced.verboseLogging", d.verboseLogging),
            defaultUserAgent = r.stringOrNull("advanced.defaultUserAgent", d.defaultUserAgent),
            dohProvider = r.stringOrNull("advanced.dohProvider", d.dohProvider),
        )
    }
}
