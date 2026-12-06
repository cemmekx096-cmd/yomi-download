// app/src/test/java/id/yomi/app/download/service/ServiceTaskInfosTest.kt
package id.yomi.app.download.service

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ServiceTaskInfosTest {

    private fun task(
        status: DownloadStatus,
        pending: String? = null,
        done: Long = 5,
        total: Long? = 50,
        series: String = "Judul",
        label: String = "E1",
    ) = DownloadTaskEntity(
        id = 7, episodeId = "e", seriesId = "s", seriesTitle = series, episodeLabel = label,
        type = DownloadType.HTTP_RANGE, mediaUrl = "https://a.b/v.mp4", status = status, queueOrder = 1,
        seriesFolder = "Judul", fileName = "Judul - E1.mp4", outputExtension = "mp4",
        pendingDecision = pending, bytesDone = done, bytesTotal = total, errorMessage = "pesan",
        createdAtMillis = 1L, updatedAtMillis = 1L,
    )

    private val live = LiveSnapshot(bytesDone = 20, bytesTotal = 100, speedBytesPerSec = 3, etaSeconds = 9, phase = "Video")

    @Test fun `selesai dan dibatalkan dibuang`() {
        assertNull(ServiceTaskInfos.from(task(DownloadStatus.COMPLETED), null))
        assertNull(ServiceTaskInfos.from(task(DownloadStatus.CANCELED), null))
    }

    @Test fun `running memakai angka hidup`() {
        val i = ServiceTaskInfos.from(task(DownloadStatus.RUNNING), live)!!
        assertEquals(20L, i.bytesDone)
        assertEquals(100L, i.bytesTotal)
        assertEquals(3L, i.speedBytesPerSec)
        assertEquals(9L, i.etaSeconds)
        assertEquals("Video", i.phase)
    }

    @Test fun `running tanpa data hidup memakai angka database`() {
        val i = ServiceTaskInfos.from(task(DownloadStatus.RUNNING), null)!!
        assertEquals(5L, i.bytesDone)
        assertEquals(50L, i.bytesTotal)
        assertEquals(0L, i.speedBytesPerSec)
        assertNull(i.phase)
    }

    @Test fun `data hidup diabaikan bila tidak sedang running`() {
        val i = ServiceTaskInfos.from(task(DownloadStatus.PAUSED), live)!!
        assertEquals(5L, i.bytesDone)
        assertEquals(0L, i.speedBytesPerSec)
        assertNull(i.phase)
    }

    @Test fun `jenis pertanyaan hanya saat dijeda`() {
        assertEquals(TrackKind.AUDIO, ServiceTaskInfos.from(task(DownloadStatus.PAUSED, pending = "AUDIO"), null)!!.pendingKind)
        assertNull(ServiceTaskInfos.from(task(DownloadStatus.QUEUED, pending = "AUDIO"), null)!!.pendingKind)
        assertNull(ServiceTaskInfos.from(task(DownloadStatus.PAUSED), null)!!.pendingKind)
    }

    @Test fun `judul menggabungkan seri dan episode, melewati yang kosong`() {
        assertEquals("Judul - E1", ServiceTaskInfos.from(task(DownloadStatus.QUEUED), null)!!.title)
        assertEquals("Judul", ServiceTaskInfos.from(task(DownloadStatus.QUEUED, label = " "), null)!!.title)
    }

    @Test fun `fromAll membuang yang tidak relevan`() {
        val list = listOf(task(DownloadStatus.RUNNING), task(DownloadStatus.COMPLETED))
        val out = ServiceTaskInfos.fromAll(list) { live }
        assertEquals(1, out.size)
        assertNotNull(out.first())
    }
}
