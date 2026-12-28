// path: app/src/test/java/id/yomi/app/ui/downloads/QueueNoteTest.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueNoteTest {

    private fun task(status: DownloadStatus, error: String? = null, skip: String? = null) = TaskState(
        id = TaskId("1"), episodeId = EpisodeId("s/e1"), seriesId = SeriesId("s:a"),
        seriesTitle = "A", episodeLabel = "Ep 1", status = status, percent = 10,
        bytesDone = 1, bytesTotal = 10, speedBytesPerSec = 0, etaSeconds = null, queuePosition = 1,
        error = error, skipLabel = skip,
    )

    @Test fun `jeda dengan alasan menampilkan alasan`() {
        assertEquals("Ruang habis", queueNoteOf(task(DownloadStatus.PAUSED, error = "Ruang habis")))
    }

    @Test fun `antre menunggu wifi menampilkan alasan`() {
        assertEquals("Menunggu Wi-Fi", queueNoteOf(task(DownloadStatus.QUEUED, error = "Menunggu Wi-Fi")))
    }

    @Test fun `jeda menunggu keputusan tidak diulang karena punya tombol sendiri`() {
        assertNull(queueNoteOf(task(DownloadStatus.PAUSED, error = "Audio bermasalah?", skip = "Lanjut tanpa audio")))
    }

    @Test fun `tanpa alasan atau alasan kosong tidak ada keterangan`() {
        assertNull(queueNoteOf(task(DownloadStatus.PAUSED)))
        assertNull(queueNoteOf(task(DownloadStatus.QUEUED, error = "   ")))
    }

    @Test fun `gagal, berjalan, dan menggabung tidak memakai keterangan ini`() {
        assertNull(queueNoteOf(task(DownloadStatus.FAILED, error = "Link mati")))
        assertNull(queueNoteOf(task(DownloadStatus.RUNNING, error = "sisa lama")))
        assertNull(queueNoteOf(task(DownloadStatus.MERGING, error = "sisa lama")))
    }

    @Test fun `alasan dipangkas dari spasi`() {
        assertEquals("Ruang habis", queueNoteOf(task(DownloadStatus.PAUSED, error = "  Ruang habis \n")))
    }
}
