// path: app/src/test/java/id/yomi/app/ui/updates/UpdatesAndBadgesTest.kt
package id.yomi.app.ui.updates

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.ui.component.dateLabel
import id.yomi.app.ui.component.dayDifference
import id.yomi.app.ui.shell.shellBadgeCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesAndBadgesTest {
    private val hour = 3_600_000L
    private val day = 24 * hour

    private fun item(id: String, newEpisodes: Int) = SeriesSummary(
        id = SeriesId(id),
        sourceId = null,
        title = id,
        coverUrl = null,
        badges = PosterBadges(isFavorite = true, newEpisodeCount = newEpisodes),
    )

    // ---- UpdatesUiState ----

    @Test
    fun uiState_totalDanKosong() {
        assertTrue(UpdatesUiState().isEmpty)
        assertEquals(0, UpdatesUiState().totalSeries)
        val state = UpdatesUiState(groups = listOf(DatedGroup(day, listOf(item("a", 1), item("b", 2))), DatedGroup(2 * day, listOf(item("c", 3)))))
        assertEquals(3, state.totalSeries)
        assertFalse(state.isEmpty)
    }

    @Test
    fun uiState_bawaanMengikutiPengaturanTampilan() {
        val state = UpdatesUiState()
        assertTrue(state.relativeDates)
        assertNull(state.datePattern)
        assertNull(state.error)
        assertFalse(state.isRefreshing)
    }

    // ---- lencana navigasi ----

    @Test
    fun lencana_menjumlahkanEpisodeBaruDariSemuaKelompok() {
        val groups = listOf(DatedGroup(day, listOf(item("a", 2), item("b", 1))), DatedGroup(2 * day, listOf(item("c", 4))))
        val counts = shellBadgeCounts(groups, queueSize = 3, showNewEpisodeBadge = true)
        assertEquals(7, counts.newEpisodes)
        assertEquals(3, counts.queue)
    }

    @Test
    fun lencana_episodeBaruDisembunyikanBilaDimatikan() {
        val groups = listOf(DatedGroup(day, listOf(item("a", 2))))
        val counts = shellBadgeCounts(groups, queueSize = 1, showNewEpisodeBadge = false)
        assertEquals(0, counts.newEpisodes)
        assertEquals(1, counts.queue)
    }

    @Test
    fun lencana_kosongDanAntreanTidakNegatif() {
        val counts = shellBadgeCounts(emptyList(), queueSize = -2, showNewEpisodeBadge = true)
        assertEquals(0, counts.newEpisodes)
        assertEquals(0, counts.queue)
    }

    // ---- label tanggal ----

    @Test
    fun selisihHari_zonaUtc() {
        val now = 10 * day + 5 * hour
        assertEquals(0L, dayDifference(10 * day, now, 0L))
        assertEquals(1L, dayDifference(9 * day, now, 0L))
        assertEquals(5L, dayDifference(5 * day, now, 0L))
        assertEquals(-1L, dayDifference(11 * day, now, 0L))
    }

    @Test
    fun selisihHari_zonaPlusTujuhJam() {
        // 20:00 UTC = 03:00 hari berikutnya di UTC+7, jadi awal hari lokal "hari ini" jatuh pada 17:00 UTC.
        val now = 10 * day + 20 * hour
        val offset = 7 * hour
        assertEquals(0L, dayDifference(10 * day + 17 * hour, now, offset))
        assertEquals(1L, dayDifference(9 * day + 17 * hour, now, offset))
    }

    private fun label(dayStart: Long, relative: Boolean): String =
        dateLabel(dayStart, nowMillis = 10 * day + 5 * hour, zoneOffsetMillis = 0L, relative = relative, todayText = "Hari ini", yesterdayText = "Kemarin") { "tgl-$it" }

    @Test
    fun label_hariIniDanKemarinBilaRelatif() {
        assertEquals("Hari ini", label(10 * day, relative = true))
        assertEquals("Kemarin", label(9 * day, relative = true))
    }

    @Test
    fun label_hariLainMemakaiFormat() {
        assertEquals("tgl-${8 * day}", label(8 * day, relative = true))
        assertEquals("tgl-${11 * day}", label(11 * day, relative = true))
    }

    @Test
    fun label_nonRelatifSelaluMemakaiFormat() {
        assertEquals("tgl-${10 * day}", label(10 * day, relative = false))
        assertEquals("tgl-${9 * day}", label(9 * day, relative = false))
    }
}
