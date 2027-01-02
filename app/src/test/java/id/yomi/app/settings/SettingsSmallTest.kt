// app/src/test/java/id/yomi/app/settings/SettingsSmallTest.kt
package id.yomi.app.settings

import id.yomi.app.contract.DownloadSettings
import id.yomi.app.download.manager.EngineSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSmallTest {

    @Test fun engineMapperCopiesUserFieldsAndKeepsHostLimit() {
        val current = EngineSettings(maxConcurrentTasks = 1, connectionsPerFile = 1, speedLimitKbps = null, connectionsPerHost = 12)
        val out = EngineSettingsMapper.from(DownloadSettings(maxConcurrentTasks = 4, connectionsPerFile = 6, speedLimitKbps = 1000), current)
        assertEquals(EngineSettings(4, 6, 1000, 12), out)
    }

    @Test fun planDisabledWhenNullOrNonPositive() {
        assertEquals(UpdateSchedulePlan.Disabled, UpdateSchedulePlan.of(null))
        assertEquals(UpdateSchedulePlan.Disabled, UpdateSchedulePlan.of(0))
        assertEquals(UpdateSchedulePlan.Disabled, UpdateSchedulePlan.of(-3))
    }

    @Test fun planEveryHoursAndCappedAtAWeek() {
        assertEquals(UpdateSchedulePlan.Every(1), UpdateSchedulePlan.of(1))
        assertEquals(UpdateSchedulePlan.Every(6), UpdateSchedulePlan.of(6))
        assertEquals(UpdateSchedulePlan.Every(168), UpdateSchedulePlan.of(168))
        assertEquals(UpdateSchedulePlan.Every(168), UpdateSchedulePlan.of(500))
    }

    @Test fun autoUpdateLabels() {
        assertEquals("Mati", SettingsChoices.autoUpdateLabel(null))
        assertEquals("Mati", SettingsChoices.autoUpdateLabel(0))
        assertEquals("Tiap 6 jam", SettingsChoices.autoUpdateLabel(6))
        assertEquals("Tiap 12 jam", SettingsChoices.autoUpdateLabel(12))
        assertEquals("Tiap hari", SettingsChoices.autoUpdateLabel(24))
        assertEquals("Tiap 48 jam", SettingsChoices.autoUpdateLabel(48))
    }

    @Test fun speedLabels() {
        assertEquals("Tanpa batas", SettingsChoices.speedLabel(null))
        assertEquals("Tanpa batas", SettingsChoices.speedLabel(0))
        assertEquals("500 kbps", SettingsChoices.speedLabel(500))
        assertEquals("999 kbps", SettingsChoices.speedLabel(999))
        assertEquals("1 Mbps", SettingsChoices.speedLabel(1000))
        assertEquals("10 Mbps", SettingsChoices.speedLabel(10000))
        assertEquals("1.5 Mbps", SettingsChoices.speedLabel(1500))
    }

    @Test fun everyChoiceHasADistinctLabel() {
        val a = SettingsChoices.autoUpdateHours.map(SettingsChoices::autoUpdateLabel)
        val s = SettingsChoices.speedLimitKbps.map(SettingsChoices::speedLabel)
        assertEquals(a.size, a.toSet().size)
        assertEquals(s.size, s.toSet().size)
        assertTrue(SettingsChoices.autoUpdateHours.first() == null && SettingsChoices.speedLimitKbps.first() == null)
    }

    @Test fun `hanya Wi-Fi ikut ke rencana jadwal`() {
        assertEquals(UpdateSchedulePlan.Every(6, unmeteredOnly = true), UpdateSchedulePlan.of(6, wifiOnly = true))
        assertEquals(UpdateSchedulePlan.Every(6, unmeteredOnly = false), UpdateSchedulePlan.of(6, wifiOnly = false))
        assertEquals(UpdateSchedulePlan.Every(168, unmeteredOnly = true), UpdateSchedulePlan.of(500, wifiOnly = true))
    }

    @Test fun `hanya Wi-Fi tidak menghidupkan jadwal yang mati`() {
        assertEquals(UpdateSchedulePlan.Disabled, UpdateSchedulePlan.of(null, wifiOnly = true))
        assertEquals(UpdateSchedulePlan.Disabled, UpdateSchedulePlan.of(0, wifiOnly = true))
    }

    @Test fun `tanpa argumen wifi bawaannya semua jaringan`() {
        assertEquals(false, (UpdateSchedulePlan.of(6) as UpdateSchedulePlan.Every).unmeteredOnly)
    }
}
