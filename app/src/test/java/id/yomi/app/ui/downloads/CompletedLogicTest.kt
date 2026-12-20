// path: app/src/test/java/id/yomi/app/ui/downloads/CompletedLogicTest.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletedLogicTest {

    private fun item(id: String, size: Long = 25_300_000L, format: String = "mp4", source: String? = "Sumber Demo") = CompletedDownload(
        taskId = TaskId(id),
        episodeId = EpisodeId("e-$id"),
        seriesId = SeriesId("s"),
        seriesTitle = "Judul",
        episodeLabel = "Episode 1",
        sizeBytes = size,
        format = format,
        sourceName = source,
        completedAtMillis = 0L,
        fileExists = true,
        fileUri = null,
    )

    @Test
    fun completedIds_menggabungkanSemuaKelompok() {
        val groups = listOf(DatedGroup(2L, listOf(item("a"), item("b"))), DatedGroup(1L, listOf(item("c"))))
        assertEquals(setOf(TaskId("a"), TaskId("b"), TaskId("c")), completedIds(groups))
        assertTrue(completedIds(emptyList()).isEmpty())
    }

    @Test
    fun totalCompletedSize_menjumlahkan() {
        val groups = listOf(DatedGroup(2L, listOf(item("a", 100), item("b", 200))), DatedGroup(1L, listOf(item("c", 50))))
        assertEquals(350L, totalCompletedSize(groups))
        assertEquals(0L, totalCompletedSize(emptyList()))
    }

    @Test
    fun completedMeta_formatUkuranDanSumber() {
        assertEquals("mp4 · 24.13 MiB · Sumber Demo", completedMeta(item("a"), Locale.US))
    }

    @Test
    fun completedMeta_melewatiBagianKosong() {
        assertEquals("mkv · 24.13 MiB", completedMeta(item("a", format = "mkv", source = null), Locale.US))
        assertEquals("24.13 MiB", completedMeta(item("a", format = "", source = ""), Locale.US))
    }

    @Test
    fun uiState_bawaanTanggalRelatif() {
        val state = DownloadsUiState()
        assertTrue(state.relativeDates)
        assertEquals(null, state.datePattern)
        assertEquals(0, state.completedCount)
    }
}
