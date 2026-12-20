// path: app/src/test/java/id/yomi/app/ui/downloads/DownloadsLogicTest.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsLogicTest {

    private fun task(position: Int, status: DownloadStatus, percent: Int = 0) = TaskState(
        id = TaskId("t$position"),
        episodeId = EpisodeId("e$position"),
        seriesId = SeriesId("s"),
        seriesTitle = "Judul",
        episodeLabel = "Episode $position",
        status = status,
        percent = percent,
        bytesDone = 0L,
        bytesTotal = 100L,
        speedBytesPerSec = 0L,
        etaSeconds = null,
        queuePosition = position,
    )

    // ---- format ----

    @Test
    fun formatFileSize_dibawahSatuKibDalamByte() {
        assertEquals("0 B", formatFileSize(0, Locale.US))
        assertEquals("1023 B", formatFileSize(1023, Locale.US))
        assertEquals("0 B", formatFileSize(-5, Locale.US))
    }

    @Test
    fun formatFileSize_satuanBiner() {
        assertEquals("1.50 KiB", formatFileSize(1536, Locale.US))
        assertEquals("1.00 MiB", formatFileSize(1_048_576, Locale.US))
        assertEquals("24.13 MiB", formatFileSize(25_300_000, Locale.US))
        assertEquals("1.00 GiB", formatFileSize(1_073_741_824L, Locale.US))
    }

    @Test
    fun formatSpeed_menambahkanSatuanPerDetik() {
        assertEquals("2.29 MiB/dtk", formatSpeed(2_400_000, Locale.US))
        assertEquals("512 B/dtk", formatSpeed(512, Locale.US))
    }

    @Test
    fun formatEta_menitDanJam() {
        assertEquals("0:45", formatEta(45))
        assertEquals("1:05", formatEta(65))
        assertEquals("1:02:05", formatEta(3725))
    }

    @Test
    fun formatEta_nullDanNegatifJadiNol() {
        assertEquals("0:00", formatEta(null))
        assertEquals("0:00", formatEta(-10))
    }

    // ---- gaya bar ----

    @Test
    fun progressStyleOf_satuUntukSatuStatus() {
        assertEquals(ProgressStyle.DOWNLOADING, progressStyleOf(DownloadStatus.RUNNING))
        assertEquals(ProgressStyle.MERGING, progressStyleOf(DownloadStatus.MERGING))
        assertEquals(ProgressStyle.COMPLETED, progressStyleOf(DownloadStatus.COMPLETED))
        assertEquals(ProgressStyle.PAUSED, progressStyleOf(DownloadStatus.PAUSED))
        assertEquals(ProgressStyle.QUEUED, progressStyleOf(DownloadStatus.QUEUED))
        assertEquals(ProgressStyle.FAILED, progressStyleOf(DownloadStatus.FAILED))
    }

    // ---- tombol melayang ----

    @Test
    fun fabMode_jedaSemuaBilaAdaYangBerjalanAtauAntre() {
        assertEquals(QueueFabMode.PAUSE_ALL, queueFabMode(listOf(task(1, DownloadStatus.RUNNING), task(2, DownloadStatus.PAUSED))))
        assertEquals(QueueFabMode.PAUSE_ALL, queueFabMode(listOf(task(1, DownloadStatus.QUEUED))))
        assertEquals(QueueFabMode.PAUSE_ALL, queueFabMode(listOf(task(1, DownloadStatus.MERGING))))
    }

    @Test
    fun fabMode_lanjutkanSemuaBilaHanyaYangDijeda() {
        assertEquals(QueueFabMode.RESUME_ALL, queueFabMode(listOf(task(1, DownloadStatus.PAUSED), task(2, DownloadStatus.FAILED))))
    }

    @Test
    fun fabMode_tanpaTombolBilaKosongAtauHanyaGagal() {
        assertNull(queueFabMode(emptyList()))
        assertNull(queueFabMode(listOf(task(1, DownloadStatus.FAILED))))
    }

    @Test
    fun uiState_allPausedMengikutiFab() {
        assertTrue(DownloadsUiState(queue = listOf(task(1, DownloadStatus.PAUSED))).allPaused)
        assertFalse(DownloadsUiState(queue = listOf(task(1, DownloadStatus.RUNNING))).allPaused)
        assertFalse(DownloadsUiState().allPaused)
    }

    @Test
    fun uiState_hitunganTab() {
        val state = DownloadsUiState(queue = listOf(task(1, DownloadStatus.RUNNING), task(2, DownloadStatus.QUEUED)))
        assertEquals(2, state.queueCount)
        assertEquals(0, state.completedCount)
    }

    // ---- menu baris ----

    @Test
    fun rowCapabilities_urutanPindah() {
        val first = rowCapabilities(task(1, DownloadStatus.RUNNING), queueSize = 3)
        assertFalse(first.canMoveUp)
        assertTrue(first.canMoveDown)
        val last = rowCapabilities(task(3, DownloadStatus.QUEUED), queueSize = 3)
        assertTrue(last.canMoveUp)
        assertFalse(last.canMoveDown)
    }

    @Test
    fun rowCapabilities_jedaLanjutDanCobaLagi() {
        val running = rowCapabilities(task(1, DownloadStatus.RUNNING), 1)
        assertTrue(running.canPause)
        assertFalse(running.canResume)
        val paused = rowCapabilities(task(1, DownloadStatus.PAUSED), 1)
        assertTrue(paused.canResume)
        assertFalse(paused.canPause)
        val failed = rowCapabilities(task(1, DownloadStatus.FAILED), 1)
        assertTrue(failed.canRetry)
        assertFalse(failed.canPause)
        assertFalse(rowCapabilities(task(1, DownloadStatus.MERGING), 1).canPause)
    }
}
