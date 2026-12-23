// app/src/test/java/id/yomi/app/adapter/EpisodeSelectionTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeSelectionTest {

    private fun ep(n: Float, watched: Boolean = false, dl: EpisodeDownloadState = EpisodeDownloadState.NONE) = Episode(
        id = EpisodeId("s/e$n"), seriesId = SeriesId("s:a"), number = n, title = null, uploadedAtMillis = null, summary = null,
        thumbnailUrl = null, isWatched = watched, isBookmarked = false, watchedPositionMs = 0, durationMs = null,
        downloadState = dl, downloadPercent = 0, localUri = null,
    )

    private fun ids(s: Set<EpisodeId>) = s.map { it.value }

    private val list = listOf(
        ep(3f, watched = true, dl = EpisodeDownloadState.COMPLETED),
        ep(1f, watched = true),
        ep(2f, dl = EpisodeDownloadState.DOWNLOADING),
        ep(4f, dl = EpisodeDownloadState.FAILED),
        ep(5f),
    )

    @Test fun `semua memilih setiap episode`() {
        assertEquals(5, EpisodeSelection.all(list).size)
    }

    @Test fun `belum ditonton melewati yang sudah ditonton`() {
        assertEquals(listOf("s/e2.0", "s/e4.0", "s/e5.0"), ids(EpisodeSelection.unwatched(list)))
    }

    @Test fun `belum diunduh memilih yang kosong dan yang gagal saja`() {
        assertEquals(listOf("s/e1.0", "s/e4.0", "s/e5.0"), ids(EpisodeSelection.notDownloaded(list)))
    }

    @Test fun `toggle menambah lalu mengeluarkan`() {
        val id = EpisodeId("s/e1.0")
        val once = EpisodeSelection.toggle(emptySet(), id)
        assertEquals(setOf(id), once)
        assertEquals(emptySet<EpisodeId>(), EpisodeSelection.toggle(once, id))
    }

    @Test fun `urutan pilihan menurut nomor naik`() {
        val sel = setOf(EpisodeId("s/e5.0"), EpisodeId("s/e1.0"), EpisodeId("s/e3.0"))
        assertEquals(listOf("s/e1.0", "s/e3.0", "s/e5.0"), EpisodeSelection.ordered(list, sel).map { it.value })
        assertEquals(emptyList<EpisodeId>(), EpisodeSelection.ordered(list, emptySet()))
    }
}
