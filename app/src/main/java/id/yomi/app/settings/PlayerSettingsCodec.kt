// app/src/test/java/id/yomi/app/settings/SettingsCodecTest.kt
package id.yomi.app.settings

import id.yomi.app.contract.AdvancedSettings
import id.yomi.app.contract.AppSettings
import id.yomi.app.contract.ColorSchemeId
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.DoubleTapAction
import id.yomi.app.contract.DownloadSettings
import id.yomi.app.contract.FileFormat
import id.yomi.app.contract.HomeSettings
import id.yomi.app.contract.NetSpeedPosition
import id.yomi.app.contract.PlayerOrientation
import id.yomi.app.contract.PlayerSettings
import id.yomi.app.contract.QualityPreference
import id.yomi.app.contract.StartTab
import id.yomi.app.contract.StorageSettings
import id.yomi.app.contract.SubtitleEdge
import id.yomi.app.contract.SubtitleFont
import id.yomi.app.contract.SubtitleStyle
import id.yomi.app.contract.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCodecTest {

    /** Setiap kolom diubah dari bawaannya. */
    private fun allChanged() = AppSettings(
        display = DisplaySettings(
            themeMode = ThemeMode.DARK, colorScheme = ColorSchemeId.TEAL_TURQUOISE, pureBlackDark = true,
            appLanguageTag = "id", startTab = StartTab.HISTORY, dateFormat = "dd/MM/yyyy", relativeTimestamps = false,
        ),
        home = HomeSettings(autoUpdateEveryHours = 12, showNewEpisodeBadge = false, refreshMetadataOnUpdate = true),
        downloads = DownloadSettings(
            wifiOnly = true, speedLimitKbps = 2000, maxConcurrentTasks = 5, connectionsPerFile = 9,
            hlsParallelSegments = 3, episodesPerBatch = 11, defaultFormat = FileFormat.MKV,
            defaultQuality = QualityPreference.LOWEST, autoDeleteAfterWatched = true,
            downloadNextWhileWatching = true, preferredHeight = 720, preferredProviders = listOf("streamwish", "yourupload"),
        ),
        player = PlayerSettings(
            markWatchedAtPercent = 90, saveWatchPosition = false, orientation = PlayerOrientation.LANDSCAPE,
            autoPlayNext = false, rememberBrightness = true, rememberVolume = true, preciseSeek = true,
            pitchCorrection = false, drawIntoCutout = false, hideControlsOnOpen = true, volumeAsPercent = false,
            statusBarWithControls = true, reduceAnimations = true, controlsHideDelayMs = 6000,
            panelOpacityPercent = 30, showLoadingSpinner = false, netSpeedPosition = NetSpeedPosition.TOP_LEFT,
            skipSeconds = 90, netflixStyleSkip = false, skipButtonTimeoutSec = 8, pipEnabled = false,
            autoPipOnLeave = true, gesturesEnabled = false, swapVolumeBrightnessSides = true,
            horizontalSeekGesture = false, showSeekBarWhileSeeking = true, doubleTapSeconds = 15,
            doubleTapLeft = DoubleTapAction.PLAY_PAUSE, doubleTapCenter = DoubleTapAction.SEEK,
            doubleTapRight = DoubleTapAction.PLAY_PAUSE,
            preferredSubtitleLanguages = listOf("en", "id"), preferredAudioLanguages = listOf("id"),
            subtitleStyle = SubtitleStyle(
                textSizeFraction = 0.07f, bold = true, italic = true, font = SubtitleFont.MONOSPACE,
                textColorArgb = 0xFFFFFF00, backgroundColorArgb = 0x80000000, edge = SubtitleEdge.DROP_SHADOW,
                edgeColorArgb = 0xFF112233, bottomPaddingFraction = 0.15f,
            ),
            externalPlayerPackage = "org.videolan.vlc",
        ),
        storage = StorageSettings(rootUri = "content://tree/yomi", autoBackupEveryHours = null, keepBackups = 9),
        advanced = AdvancedSettings(verboseLogging = true, defaultUserAgent = "Yomi/1", dohProvider = "https://dns.example/q"),
        incognito = true,
    )

    // Pagar: bila kolom baru ditambah ke kontrak, tes ini gagal sampai allChanged() dan kodek diperbarui.
    private fun assertEveryLeafDiffers(a: Any, b: Any, path: String) {
        for (f in a.javaClass.declaredFields) {
            if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
            f.isAccessible = true
            val x = f.get(a)
            val y = f.get(b)
            val here = "$path.${f.name}"
            if (x != null && y != null && x.javaClass.name.startsWith("id.yomi.app.contract.") && !x.javaClass.isEnum) {
                assertEveryLeafDiffers(x, y, here)
            } else {
                assertNotEquals("kolom $here belum diubah di allChanged()", x, y)
            }
        }
    }

    @Test fun testFixtureChangesEveryField() {
        assertEveryLeafDiffers(AppSettings(), allChanged(), "AppSettings")
    }

    @Test fun defaultsRoundTrip() {
        assertEquals(AppSettings(), SettingsCodec.decode(SettingsCodec.encode(AppSettings())))
    }

    @Test fun everyFieldRoundTrips() {
        val s = allChanged()
        assertEquals(s, SettingsCodec.decode(SettingsCodec.encode(s)))
    }

    @Test fun emptyMapGivesDefaults() {
        assertEquals(AppSettings(), SettingsCodec.decode(emptyMap()))
    }

    @Test fun unknownKeysAreIgnored() {
        val m = SettingsCodec.encode(allChanged()) + ("future.setting" to "x")
        assertEquals(allChanged(), SettingsCodec.decode(m))
    }

    @Test fun garbageValuesFallBackToDefaults() {
        val m = mapOf(
            "display.themeMode" to "NEON",
            "player.skipSeconds" to "banyak",
            "player.pipEnabled" to "mungkin",
            "subtitle.textSizeFraction" to "NaN",
            "subtitle.textColorArgb" to "merah",
            "downloads.maxConcurrentTasks" to "",
        )
        assertEquals(AppSettings(), SettingsCodec.decode(m))
    }

    @Test fun numbersOutsideRangeAreClamped() {
        val m = mapOf(
            "downloads.maxConcurrentTasks" to "99",
            "downloads.connectionsPerFile" to "0",
            "player.markWatchedAtPercent" to "500",
            "player.panelOpacityPercent" to "-4",
            "player.controlsHideDelayMs" to "10",
            "subtitle.textSizeFraction" to "9.0",
            "subtitle.bottomPaddingFraction" to "-1.0",
            "home.autoUpdateEveryHours" to "100000",
        )
        val s = SettingsCodec.decode(m)
        assertEquals(8, s.downloads.maxConcurrentTasks)
        assertEquals(1, s.downloads.connectionsPerFile)
        assertEquals(100, s.player.markWatchedAtPercent)
        assertEquals(0, s.player.panelOpacityPercent)
        assertEquals(1000, s.player.controlsHideDelayMs)
        assertEquals(0.2f, s.player.subtitleStyle.textSizeFraction, 0f)
        assertEquals(0f, s.player.subtitleStyle.bottomPaddingFraction, 0f)
        assertEquals(168, s.home.autoUpdateEveryHours)
    }

    @Test fun explicitNullDiffersFromMissingKey() {
        val off = SettingsCodec.decode(SettingsCodec.encode(AppSettings(home = HomeSettings(autoUpdateEveryHours = null))))
        assertNull(off.home.autoUpdateEveryHours)
        assertEquals(6, SettingsCodec.decode(emptyMap()).home.autoUpdateEveryHours)

        val noBackup = SettingsCodec.decode(SettingsCodec.encode(AppSettings(storage = StorageSettings(autoBackupEveryHours = null))))
        assertNull(noBackup.storage.autoBackupEveryHours)
        assertEquals(12, SettingsCodec.decode(emptyMap()).storage.autoBackupEveryHours)
    }

    @Test fun speedLimitZeroOrNegativeMeansUnlimited() {
        assertNull(SettingsCodec.decode(mapOf("downloads.speedLimitKbps" to "0")).downloads.speedLimitKbps)
        assertNull(SettingsCodec.decode(mapOf("downloads.speedLimitKbps" to "-5")).downloads.speedLimitKbps)
        assertEquals(800, SettingsCodec.decode(mapOf("downloads.speedLimitKbps" to "800")).downloads.speedLimitKbps)
    }

    @Test fun emptyListsRoundTripAsEmpty() {
        val s = AppSettings(
            downloads = DownloadSettings(preferredProviders = emptyList()),
            player = PlayerSettings(preferredSubtitleLanguages = emptyList()),
        )
        val back = SettingsCodec.decode(SettingsCodec.encode(s))
        assertTrue(back.downloads.preferredProviders.isEmpty())
        assertTrue(back.player.preferredSubtitleLanguages.isEmpty())
    }

    @Test fun listItemsAreTrimmedAndBlankOnesDropped() {
        val s = SettingsCodec.decode(mapOf("player.preferredAudioLanguages" to " ja \n\n en\n  "))
        assertEquals(listOf("ja", "en"), s.player.preferredAudioLanguages)
    }

    @Test fun stringNullMarkRoundTrips() {
        val s = AppSettings(display = DisplaySettings(appLanguageTag = null), advanced = AdvancedSettings(defaultUserAgent = null))
        val back = SettingsCodec.decode(SettingsCodec.encode(s))
        assertNull(back.display.appLanguageTag)
        assertNull(back.advanced.defaultUserAgent)
    }

    @Test fun colorsKeepFullArgbRange() {
        val s = AppSettings(player = PlayerSettings(subtitleStyle = SubtitleStyle(textColorArgb = 0xFFABCDEF, backgroundColorArgb = 0L)))
        val back = SettingsCodec.decode(SettingsCodec.encode(s)).player.subtitleStyle
        assertEquals(0xFFABCDEFL, back.textColorArgb)
        assertEquals(0L, back.backgroundColorArgb)
    }

    @Test fun normalizeClampsAnEditedObject() {
        val edited = AppSettings(downloads = DownloadSettings(maxConcurrentTasks = 50, speedLimitKbps = 0))
        val n = SettingsCodec.normalize(edited)
        assertEquals(8, n.downloads.maxConcurrentTasks)
        assertNull(n.downloads.speedLimitKbps)
        assertEquals(n, SettingsCodec.normalize(n))
    }

    @Test fun incognitoDefaultsOffAndRoundTrips() {
        assertFalse(SettingsCodec.decode(emptyMap()).incognito)
        assertTrue(SettingsCodec.decode(SettingsCodec.encode(AppSettings(incognito = true))).incognito)
    }
}
