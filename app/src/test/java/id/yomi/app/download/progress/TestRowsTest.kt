// app/src/test/java/id/yomi/app/download/progress/TestRowsTest.kt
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

class TestRowsTest {

    private fun task(
        status: DownloadStatus,
        done: Long = 0,
        total: Long? = null,
        error: String? = null,
        finalUri: String? = null,
    ) = DownloadTaskEntity(
        id = 7, episodeId = "uji-1", seriesId = "uji-unduh", seriesTitle = "Uji Unduh", episodeLabel = "film",
        type = DownloadType.HTTP_RANGE, mediaUrl = "https://a.b/film.mp4", status = status, queueOrder = 1,
        seriesFolder = "Uji Unduh", fileName = "Uji Unduh - film.mp4", outputExtension = "mp4",
        bytesDone = done, bytesTotal = total, errorMessage = error, finalUri = finalUri,
        createdAtMillis = 1L, updatedAtMillis = 1L,
    )

    private fun row(t: DownloadTaskEntity, live: LiveSnapshot? = null) = TestRows.build(t, live)!!

    @Test fun `task dibatalkan tidak punya baris`() {
        assertNull(TestRows.build(task(DownloadStatus.CANCELED), null))
    }

    @Test fun `judul dari judul seri dan label episode`() {
        assertEquals("Uji Unduh - film", row(task(DownloadStatus.QUEUED)).title)
    }

    @Test fun `antre tanpa kecepatan dan bisa dijeda atau dibatalkan`() {
        val r = row(task(DownloadStatus.QUEUED))
        assertEquals("Antre", r.statusText)
        assertEquals("", r.speedText)
        assertEquals("", r.etaText)
        assertTrue(r.canPause); assertTrue(r.canCancel)
        assertFalse(r.canResume); assertFalse(r.canRetry)
    }

    @Test fun `berjalan memakai data hidup`() {
        val r = row(
            task(DownloadStatus.RUNNING, done = 100, total = 1000),
            LiveSnapshot(bytesDone = 5000, bytesTotal = 10_000, speedBytesPerSec = 2048, etaSeconds = 90),
        )
        assertEquals(50, r.percent)
        assertFalse(r.indeterminate)
        assertEquals("4,9 KB / 9,8 KB", r.progressText)
        assertEquals("2,0 KB/s", r.speedText)
        assertEquals("1 mnt 30 dtk", r.etaText)
        assertTrue(r.canPause); assertFalse(r.canResume)
    }

    @Test fun `berjalan tanpa data hidup memakai database dan kecepatan nol`() {
        val r = row(task(DownloadStatus.RUNNING, done = 1024, total = 2048))
        assertEquals(50, r.percent)
        assertEquals("0 B/s", r.speedText)
        assertEquals("—", r.etaText)
    }

    @Test fun `berjalan tanpa total menampilkan bar tak tentu`() {
        val r = row(task(DownloadStatus.RUNNING, done = 4096), LiveSnapshot(4096, null, 1024, null))
        assertTrue(r.indeterminate)
        assertEquals(0, r.percent)
        assertEquals("4,0 KB", r.progressText)
    }

    @Test fun `data hidup diabaikan bila tidak sedang berjalan`() {
        val r = row(task(DownloadStatus.PAUSED, done = 300, total = 1000), LiveSnapshot(999, 1000, 5000, 3))
        assertEquals(30, r.percent)
        assertEquals("", r.speedText)
        assertTrue(r.canResume); assertFalse(r.canPause)
    }

    @Test fun `dijeda tidak berstatus tak tentu walau total kosong`() {
        assertFalse(row(task(DownloadStatus.PAUSED, done = 10)).indeterminate)
    }

    @Test fun `gagal menampilkan pesan dan tombol coba lagi`() {
        val r = row(task(DownloadStatus.FAILED, error = "Server menolak (HTTP 403)"))
        assertEquals("Server menolak (HTTP 403)", r.error)
        assertTrue(r.canRetry); assertTrue(r.canCancel)
        assertFalse(r.canPause)
    }

    @Test fun `gagal tanpa pesan tetap punya teks`() {
        assertEquals("Gagal tanpa pesan", row(task(DownloadStatus.FAILED)).error)
    }

    @Test fun `pesan error tidak muncul pada status lain`() {
        assertNull(row(task(DownloadStatus.PAUSED, error = "sisa lama")).error)
    }

    @Test fun `selesai penuh dengan lokasi dan tanpa tombol aksi`() {
        val r = row(task(DownloadStatus.COMPLETED, done = 2048, total = 2048, finalUri = "/sdcard/Yomi/film.mp4"))
        assertEquals(100, r.percent)
        assertEquals("/sdcard/Yomi/film.mp4", r.savedTo)
        assertEquals("2,0 KB / 2,0 KB", r.progressText)
        assertFalse(r.canPause); assertFalse(r.canResume); assertFalse(r.canRetry); assertFalse(r.canCancel)
    }

    @Test fun `selesai tanpa total memakai byte terunduh`() {
        val r = row(task(DownloadStatus.COMPLETED, done = 2048, total = null, finalUri = "x"))
        assertEquals(100, r.percent)
        assertEquals("2,0 KB / 2,0 KB", r.progressText)
    }

    @Test fun `lokasi hanya tampil saat selesai`() {
        assertNull(row(task(DownloadStatus.RUNNING, finalUri = "sisa")).savedTo)
    }

    @Test fun `menggabungkan tidak bisa dijeda dan tidak menampilkan kecepatan`() {
        val r = row(task(DownloadStatus.MERGING, done = 1000, total = 1000))
        assertEquals("Menggabungkan", r.statusText)
        assertFalse(r.canPause)
        assertTrue(r.canCancel)
        assertEquals("", r.speedText)
    }
}
