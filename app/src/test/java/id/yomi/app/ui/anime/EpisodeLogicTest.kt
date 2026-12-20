// path: app/src/test/java/id/yomi/app/ui/anime/EpisodeLogicTest.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDisplay
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class EpisodeLogicTest {

    private fun episode(
        id: String = "e1",
        number: Float = 1f,
        title: String? = null,
        watched: Boolean = false,
        bookmarked: Boolean = false,
        position: Long = 0L,
        duration: Long? = 3_614_000L,
        state: EpisodeDownloadState = EpisodeDownloadState.NONE,
        percent: Int = 0,
        localUri: String? = null,
        uploadedAt: Long? = null,
    ) = Episode(
        id = EpisodeId(id),
        seriesId = SeriesId("s"),
        number = number,
        title = title,
        uploadedAtMillis = uploadedAt,
        summary = null,
        thumbnailUrl = null,
        isWatched = watched,
        isBookmarked = bookmarked,
        watchedPositionMs = position,
        durationMs = duration,
        downloadState = state,
        downloadPercent = percent,
        localUri = localUri,
    )

    @Test
    fun formatEpisodeNumber_bulat_dan_pecahan() {
        assertEquals("5", formatEpisodeNumber(5f))
        assertEquals("12", formatEpisodeNumber(12f))
        assertEquals("5.5", formatEpisodeNumber(5.5f))
    }

    @Test
    fun formatClock_menit_dan_jam() {
        assertEquals("0:00", formatClock(0L))
        assertEquals("0:09", formatClock(9_000L))
        assertEquals("24:15", formatClock(1_455_000L))
        assertEquals("59:59", formatClock(3_599_000L))
        assertEquals("1:00:14", formatClock(3_614_000L))
    }

    @Test
    fun formatClock_negatif_dianggap_nol() {
        assertEquals("0:00", formatClock(-5_000L))
    }

    @Test
    fun episodeProgress_hanya_untuk_yang_sedang_ditonton() {
        assertNull(episodeProgress(episode(position = 0L)))
        assertNull(episodeProgress(episode(position = 1_455_000L, watched = true)))
        val progress = episodeProgress(episode(position = 1_455_000L))
        assertNotNull(progress)
        assertEquals("24:15", progress!!.position)
        assertEquals("1:00:14", progress.duration)
    }

    @Test
    fun episodeProgress_tanpa_durasi() {
        val noDuration = episodeProgress(episode(position = 1_455_000L, duration = null))
        assertEquals("24:15", noDuration!!.position)
        assertNull(noDuration.duration)
        val zeroDuration = episodeProgress(episode(position = 1_455_000L, duration = 0L))
        assertNull(zeroDuration!!.duration)
    }

    @Test
    fun showsEpisodeTitle_menurut_mode_variasi_dan_isi_judul() {
        assertTrue(showsEpisodeTitle(episode(title = "Judul"), EpisodeDisplay.TITLE, titlesVary = true))
        assertFalse(showsEpisodeTitle(episode(title = "Judul"), EpisodeDisplay.TITLE, titlesVary = false))
        assertFalse(showsEpisodeTitle(episode(title = "Judul"), EpisodeDisplay.NUMBER, titlesVary = true))
        assertFalse(showsEpisodeTitle(episode(title = null), EpisodeDisplay.TITLE, titlesVary = true))
        assertFalse(showsEpisodeTitle(episode(title = "  "), EpisodeDisplay.TITLE, titlesVary = true))
    }

    @Test
    fun episodeTitlesVary_semua_sama_atau_kosong_berarti_tidak_beragam() {
        assertFalse(episodeTitlesVary(emptyList()))
        assertFalse(episodeTitlesVary(listOf(episode("a", title = null), episode("b", title = "  "))))
        assertFalse(episodeTitlesVary(listOf(episode("a", title = "Perfect Crown"), episode("b", title = "Perfect Crown"))))
        assertFalse(episodeTitlesVary(listOf(episode("a", title = "Satu"))))
    }

    @Test
    fun episodeTitlesVary_beda_antar_episode_berarti_beragam() {
        assertTrue(episodeTitlesVary(listOf(episode("a", title = "Awal"), episode("b", title = "Akhir"))))
        assertTrue(episodeTitlesVary(listOf(episode("a", title = "Awal"), episode("b", title = null), episode("c", title = "Akhir"))))
        assertFalse(episodeTitlesVary(listOf(episode("a", title = " Sama "), episode("b", title = "Sama"))))
    }

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun formatEpisodeDate_ringkas_berbahasa_indonesia() {
        assertEquals("10 Nov 2026", formatEpisodeDate(1794268800000L, utc))
        assertEquals("5 Jan 2026", formatEpisodeDate(1767571200000L, utc))
        assertEquals("1 Agu 2026", formatEpisodeDate(1785542400000L, utc))
    }

    @Test
    fun episodeDateLabel_hanya_tanggal_atau_null() {
        val dated = episode(number = 159f, uploadedAt = 1794268800000L)
        assertEquals("10 Nov 2026", episodeDateLabel(dated, utc))
        assertNull(episodeDateLabel(episode(number = 5f), utc))
    }

    @Test
    fun firstEpisodeId_nomor_terkecil() {
        val episodes = listOf(episode("c", number = 3f), episode("a", number = 1f), episode("b", number = 2f))
        assertEquals(EpisodeId("a"), firstEpisodeId(episodes))
        assertNull(firstEpisodeId(emptyList()))
    }

    @Test
    fun showsEpisodeThumbnail_hanya_untuk_episode_offline() {
        val offline = episode(state = EpisodeDownloadState.COMPLETED, localUri = "file:///x/E1.mp4")
        val online = episode(localUri = null)
        assertTrue(showsEpisodeThumbnail(offline, showThumbnailOption = true))
        assertFalse(showsEpisodeThumbnail(offline, showThumbnailOption = false))
        assertFalse(showsEpisodeThumbnail(online, showThumbnailOption = true))
    }

    @Test
    fun downloadIndicator_semua_keadaan() {
        assertEquals(DownloadIndicator.START, downloadIndicator(EpisodeDownloadState.NONE))
        assertEquals(DownloadIndicator.SPINNER, downloadIndicator(EpisodeDownloadState.QUEUED))
        assertEquals(DownloadIndicator.RING, downloadIndicator(EpisodeDownloadState.DOWNLOADING))
        assertEquals(DownloadIndicator.RING_PAUSED, downloadIndicator(EpisodeDownloadState.PAUSED))
        assertEquals(DownloadIndicator.SPINNER, downloadIndicator(EpisodeDownloadState.MERGING))
        assertEquals(DownloadIndicator.DONE, downloadIndicator(EpisodeDownloadState.COMPLETED))
        assertEquals(DownloadIndicator.FAILED, downloadIndicator(EpisodeDownloadState.FAILED))
    }

    @Test
    fun downloadActionsFor_isi_menu_tiap_keadaan() {
        assertEquals(listOf(EpisodeDownloadAction.START), downloadActionsFor(EpisodeDownloadState.NONE))
        assertEquals(listOf(EpisodeDownloadAction.CANCEL), downloadActionsFor(EpisodeDownloadState.QUEUED))
        assertEquals(
            listOf(EpisodeDownloadAction.PAUSE, EpisodeDownloadAction.CANCEL),
            downloadActionsFor(EpisodeDownloadState.DOWNLOADING),
        )
        assertEquals(
            listOf(EpisodeDownloadAction.RESUME, EpisodeDownloadAction.CANCEL),
            downloadActionsFor(EpisodeDownloadState.PAUSED),
        )
        assertEquals(listOf(EpisodeDownloadAction.CANCEL), downloadActionsFor(EpisodeDownloadState.MERGING))
        assertEquals(listOf(EpisodeDownloadAction.DELETE), downloadActionsFor(EpisodeDownloadState.COMPLETED))
        assertEquals(
            listOf(EpisodeDownloadAction.RETRY, EpisodeDownloadAction.CANCEL),
            downloadActionsFor(EpisodeDownloadState.FAILED),
        )
    }

    @Test
    fun downloadFraction_dibatasi_nol_sampai_satu() {
        assertEquals(0.45f, downloadFraction(episode(percent = 45)), 0.0001f)
        assertEquals(1f, downloadFraction(episode(percent = 130)), 0.0001f)
        assertEquals(0f, downloadFraction(episode(percent = -10)), 0.0001f)
    }

    @Test
    fun selectionInfo_kosong() {
        val info = selectionInfo(listOf(episode("a"), episode("b")), emptySet())
        assertEquals(0, info.count)
        assertFalse(info.allBookmarked)
        assertFalse(info.allWatched)
        assertNull(info.singleId)
    }

    @Test
    fun selectionInfo_satu_episode_punya_singleId() {
        val episodes = listOf(episode("a", bookmarked = true), episode("b"))
        val info = selectionInfo(episodes, setOf(EpisodeId("a")))
        assertEquals(1, info.count)
        assertTrue(info.allBookmarked)
        assertFalse(info.allWatched)
        assertEquals(EpisodeId("a"), info.singleId)
    }

    @Test
    fun selectionInfo_banyak_episode_tanpa_singleId_dan_semua_syarat_harus_terpenuhi() {
        val episodes = listOf(
            episode("a", bookmarked = true, watched = true),
            episode("b", bookmarked = true, watched = false),
            episode("c"),
        )
        val info = selectionInfo(episodes, setOf(EpisodeId("a"), EpisodeId("b")))
        assertEquals(2, info.count)
        assertTrue(info.allBookmarked)
        assertFalse(info.allWatched)
        assertNull(info.singleId)
    }

    @Test
    fun selectionInfo_mengabaikan_id_yang_tidak_ada_di_daftar() {
        val info = selectionInfo(listOf(episode("a")), setOf(EpisodeId("a"), EpisodeId("hilang")))
        assertEquals(1, info.count)
        assertEquals(EpisodeId("a"), info.singleId)
    }

    @Test
    fun toggleSelection_tambah_dan_buang() {
        val a = EpisodeId("a")
        val once = toggleSelection(emptySet(), a)
        assertEquals(setOf(a), once)
        assertEquals(emptySet<EpisodeId>(), toggleSelection(once, a))
    }

    @Test
    fun selectionOfAll_dan_invertedSelection() {
        val episodes = listOf(episode("a"), episode("b"), episode("c"))
        assertEquals(setOf(EpisodeId("a"), EpisodeId("b"), EpisodeId("c")), selectionOfAll(episodes))
        assertEquals(
            setOf(EpisodeId("b"), EpisodeId("c")),
            invertedSelection(episodes, setOf(EpisodeId("a"))),
        )
        assertEquals(emptySet<EpisodeId>(), invertedSelection(episodes, selectionOfAll(episodes)))
    }

    @Test
    fun visibleSelection_membuang_yang_tidak_lagi_tampil() {
        val episodes = listOf(episode("a"), episode("b"))
        val chosen = setOf(EpisodeId("a"), EpisodeId("tersaring"))
        assertEquals(setOf(EpisodeId("a")), visibleSelection(chosen, episodes))
        assertEquals(emptySet<EpisodeId>(), visibleSelection(emptySet(), episodes))
    }
}
