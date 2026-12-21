// app/src/test/java/id/yomi/app/adapter/PageMappingTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.EpisodeDisplay
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.EpisodeSort
import id.yomi.app.contract.ResumeLabel
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageMappingTest {

    private fun ep(
        n: Float,
        idx: Int = n.toInt(),
        title: String? = null,
        watched: Boolean = false,
        bookmarked: Boolean = false,
        pos: Long = 0,
        upload: Long? = null,
        last: Long = 0,
        isNew: Boolean = false,
    ) = LibraryEpisodeEntity(
        episodeId = "s/e$n", seriesId = "s:a", number = n, title = title, uploadedAtMillis = upload, sortIndex = idx,
        watched = watched, bookmarked = bookmarked, positionMs = pos, lastWatchedAtMillis = last,
        firstSeenAtMillis = 1L, isNew = isNew,
    )

    private fun dl(id: Long, episode: String, status: DownloadStatus, done: Long = 0, total: Long? = null, uri: String? = null) =
        DownloadTaskEntity(
            id = id, episodeId = episode, seriesId = "s/a", seriesTitle = "A", episodeLabel = "x",
            type = DownloadType.HTTP_RANGE, mediaUrl = "u", status = status, queueOrder = id,
            seriesFolder = "A", fileName = "A", outputExtension = "mkv", bytesDone = done, bytesTotal = total,
            finalUri = uri, createdAtMillis = 1L, updatedAtMillis = 1L,
        )

    private val opts = EpisodeListOptions()
    private fun ids(list: List<id.yomi.app.contract.Episode>) = list.map { it.id.value }

    @Test fun `unduhan selesai menang dan membawa uri, persen hanya saat jalan atau jeda`() {
        val m = PageMapping.downloads(
            listOf(
                dl(1, "s/e1.0", DownloadStatus.FAILED),
                dl(2, "s/e1.0", DownloadStatus.COMPLETED, uri = "/f.mkv"),
                dl(3, "s/e1.0", DownloadStatus.RUNNING, done = 5, total = 10),
                dl(4, "s/e2.0", DownloadStatus.RUNNING, done = 50, total = 100),
                dl(5, "s/e3.0", DownloadStatus.PAUSED, done = 1, total = 4),
                dl(6, "s/e4.0", DownloadStatus.QUEUED, done = 1, total = 4),
            ),
        )
        assertEquals(EpisodeDownloadState.COMPLETED, m["s/e1.0"]!!.state)
        assertEquals("/f.mkv", m["s/e1.0"]!!.localUri)
        assertEquals(0, m["s/e1.0"]!!.percent)
        assertEquals(50, m["s/e2.0"]!!.percent)
        assertEquals(EpisodeDownloadState.PAUSED, m["s/e3.0"]!!.state)
        assertEquals(25, m["s/e3.0"]!!.percent)
        assertEquals(0, m["s/e4.0"]!!.percent)
    }

    @Test fun `task terbaru yang bukan batal dipilih bila belum ada yang selesai`() {
        val m = PageMapping.downloads(
            listOf(dl(1, "s/e1.0", DownloadStatus.FAILED), dl(2, "s/e1.0", DownloadStatus.QUEUED), dl(3, "s/e1.0", DownloadStatus.CANCELED)),
        )
        assertEquals(EpisodeDownloadState.QUEUED, m["s/e1.0"]!!.state)
        assertTrue(PageMapping.downloads(listOf(dl(1, "s/e9.0", DownloadStatus.CANCELED))).isEmpty())
    }

    @Test fun `episode tanpa unduhan berstatus NONE dan membawa data tonton`() {
        val e = PageMapping.episode(ep(2f, watched = true, bookmarked = true, pos = 77), null)
        assertEquals(EpisodeDownloadState.NONE, e.downloadState)
        assertTrue(e.isWatched); assertTrue(e.isBookmarked)
        assertEquals(77L, e.watchedPositionMs)
        assertNull(e.localUri)
        assertEquals("s:a", e.seriesId.value)
    }

    @Test fun `urutan sumber dan terbalik`() {
        val rows = listOf(ep(3f, idx = 0), ep(1f, idx = 1), ep(2f, idx = 2))
        assertEquals(listOf("s/e3.0", "s/e1.0", "s/e2.0"), ids(PageMapping.episodes(rows, emptyMap(), opts)))
        assertEquals(listOf("s/e2.0", "s/e1.0", "s/e3.0"), ids(PageMapping.episodes(rows, emptyMap(), opts.copy(descending = true))))
    }

    @Test fun `urut nomor, tanggal unggah, dan abjad`() {
        val rows = listOf(ep(3f, idx = 0, title = "Bunga", upload = 10), ep(1f, idx = 1, title = "apel", upload = 30), ep(2f, idx = 2, title = null, upload = 20))
        assertEquals(listOf("s/e1.0", "s/e2.0", "s/e3.0"), ids(PageMapping.episodes(rows, emptyMap(), opts.copy(sortBy = EpisodeSort.NUMBER))))
        assertEquals(listOf("s/e3.0", "s/e2.0", "s/e1.0"), ids(PageMapping.episodes(rows, emptyMap(), opts.copy(sortBy = EpisodeSort.UPLOAD_DATE))))
        assertEquals(listOf("s/e1.0", "s/e3.0", "s/e2.0"), ids(PageMapping.episodes(rows, emptyMap(), opts.copy(sortBy = EpisodeSort.ALPHABETICAL))))
    }

    @Test fun `saring belum ditonton, bookmark, dan terunduh`() {
        val rows = listOf(ep(1f, watched = true), ep(2f, bookmarked = true), ep(3f))
        val d = PageMapping.downloads(listOf(dl(1, "s/e3.0", DownloadStatus.COMPLETED, uri = "/x")))
        assertEquals(listOf("s/e2.0", "s/e3.0"), ids(PageMapping.episodes(rows, d, opts.copy(filterUnwatched = true))))
        assertEquals(listOf("s/e2.0"), ids(PageMapping.episodes(rows, d, opts.copy(filterBookmarked = true))))
        assertEquals(listOf("s/e3.0"), ids(PageMapping.episodes(rows, d, opts.copy(filterDownloaded = true))))
        assertEquals(EpisodeDisplay.TITLE, opts.displayMode)
    }

    @Test fun `tandai ditonton mengosongkan posisi dan penanda baru tanpa mengubah riwayat`() {
        val rows = listOf(ep(1f, pos = 500, last = 99, isNew = true), ep(2f, watched = true))
        val out = PageMapping.withWatched(rows, setOf("s/e1.0", "s/e2.0"), true)
        assertEquals(1, out.size)
        assertTrue(out[0].watched); assertEquals(0L, out[0].positionMs); assertEquals(99L, out[0].lastWatchedAtMillis)
        assertTrue(!out[0].isNew)
    }

    @Test fun `tandai belum ditonton mempertahankan penanda baru`() {
        val rows = listOf(ep(1f, watched = true, isNew = true))
        val out = PageMapping.withWatched(rows, setOf("s/e1.0"), false)
        assertTrue(!out[0].watched); assertTrue(out[0].isNew)
    }

    @Test fun `bookmark hanya mengembalikan yang berubah`() {
        val rows = listOf(ep(1f, bookmarked = true), ep(2f))
        assertEquals(listOf("s/e2.0"), PageMapping.withBookmarked(rows, setOf("s/e1.0", "s/e2.0"), true).map { it.episodeId })
        assertEquals(listOf("s/e1.0"), PageMapping.withBookmarked(rows, setOf("s/e1.0", "s/e2.0"), false).map { it.episodeId })
    }

    @Test fun `sebelumnya dan sesudahnya menurut nomor bukan urutan sumber`() {
        val rows = listOf(ep(3f, idx = 0), ep(1f, idx = 1), ep(2f, idx = 2))
        assertEquals(setOf("s/e1.0"), PageMapping.idsBefore(rows, "s/e2.0"))
        assertEquals(setOf("s/e3.0"), PageMapping.idsAfter(rows, "s/e2.0"))
        assertTrue(PageMapping.idsBefore(rows, "tidak-ada").isEmpty())
    }

    @Test fun `tujuan play melanjutkan episode yang sedang ditonton`() {
        val t = PageMapping.resumeTarget(listOf(ep(1f, watched = true), ep(2f, pos = 4000, last = 5), ep(3f)))
        assertEquals("s/e2.0", t.episodeId!!.value)
        assertEquals(ResumeLabel.CONTINUE, t.label)
        assertEquals(4000L, t.positionMs)
        assertNull(PageMapping.resumeTarget(emptyList()).episodeId)
    }
}
