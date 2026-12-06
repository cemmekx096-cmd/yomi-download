// app/src/test/java/id/yomi/app/download/progress/TestRowsTracksTest.kt
package id.yomi.app.download.progress

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tampilan baris untuk tugas multi-track: fase, peringatan, pertanyaan, dan alasan jeda. */
class TestRowsTracksTest {

    private fun task(
        status: DownloadStatus,
        error: String? = null,
        pending: String? = null,
        warning: String? = null,
    ) = DownloadTaskEntity(
        id = 3, episodeId = "e", seriesId = "s", seriesTitle = "Judul", episodeLabel = "E1",
        type = DownloadType.HTTP_RANGE, mediaUrl = "https://a.b/v.mp4", status = status, queueOrder = 1,
        seriesFolder = "Judul", fileName = "Judul - E1.mp4", outputExtension = "mp4",
        errorMessage = error, warningMessage = warning, pendingDecision = pending,
        createdAtMillis = 1L, updatedAtMillis = 1L,
    )

    private fun live(phase: String?) = LiveSnapshot(bytesDone = 10, bytesTotal = 100, speedBytesPerSec = 1, etaSeconds = 5, phase = phase)

    @Test fun `dijeda menunggu pilihan menampilkan pertanyaan dan dua pilihan`() {
        val r = TestRows.build(task(DownloadStatus.PAUSED, error = "Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?", pending = "AUDIO"), null)!!
        assertEquals("Menunggu pilihanmu", r.statusText)
        assertEquals("Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?", r.question)
        assertEquals("Lanjut tanpa audio", r.skipLabel)
        assertEquals("Coba lagi", r.resumeLabel)
        assertTrue(r.canResume)
        assertNull(r.pauseNote)
        assertNull(r.error)
    }

    @Test fun `pilihan untuk subtitle memakai kata subtitle`() {
        val r = TestRows.build(task(DownloadStatus.PAUSED, error = "x", pending = "SUBTITLE"), null)!!
        assertEquals("Lanjut tanpa subtitle", r.skipLabel)
    }

    @Test fun `pertanyaan cadangan bila pesan galat kosong`() {
        val r = TestRows.build(task(DownloadStatus.PAUSED, pending = "AUDIO"), null)!!
        assertEquals("Audio bermasalah. Lanjutkan tanpa audio?", r.question)
    }

    @Test fun `jeda biasa tanpa pertanyaan memakai tombol Lanjut dan menampilkan alasan`() {
        val r = TestRows.build(task(DownloadStatus.PAUSED, error = "Ruang penyimpanan habis"), null)!!
        assertEquals("Dijeda", r.statusText)
        assertNull(r.question)
        assertNull(r.skipLabel)
        assertEquals("Lanjut", r.resumeLabel)
        assertEquals("Ruang penyimpanan habis", r.pauseNote)
    }

    @Test fun `keputusan menunggu diabaikan bila tugas tidak sedang dijeda`() {
        for (s in listOf(DownloadStatus.QUEUED, DownloadStatus.RUNNING, DownloadStatus.FAILED)) {
            val r = TestRows.build(task(s, error = "x", pending = "AUDIO"), null)!!
            assertNull("$s", r.question)
            assertNull("$s", r.skipLabel)
        }
    }

    @Test fun `fase tampil di status saat berjalan`() {
        val r = TestRows.build(task(DownloadStatus.RUNNING), live("Audio"))!!
        assertEquals("Mengunduh · Audio", r.statusText)
        assertEquals("Audio", r.phase)
    }

    @Test fun `tanpa fase status tetap Mengunduh`() {
        val r = TestRows.build(task(DownloadStatus.RUNNING), live(null))!!
        assertEquals("Mengunduh", r.statusText)
        assertNull(r.phase)
    }

    @Test fun `fase tidak tampil bila tidak sedang berjalan`() {
        val r = TestRows.build(task(DownloadStatus.QUEUED), live("Video"))!!
        assertEquals("Antre", r.statusText)
        assertNull(r.phase)
    }

    @Test fun `peringatan tampil di semua status`() {
        for (s in listOf(DownloadStatus.RUNNING, DownloadStatus.COMPLETED, DownloadStatus.QUEUED)) {
            assertEquals("$s", "Audio dilewati atas pilihanmu.", TestRows.build(task(s, warning = "Audio dilewati atas pilihanmu."), null)!!.warning)
        }
        assertNull(TestRows.build(task(DownloadStatus.COMPLETED), null)!!.warning)
    }

    @Test fun `tugas biasa tidak mendapat tombol pilihan`() {
        val r = TestRows.build(task(DownloadStatus.PAUSED), null)!!
        assertFalse(r.skipLabel != null)
        assertEquals("Lanjut", r.resumeLabel)
    }
}
