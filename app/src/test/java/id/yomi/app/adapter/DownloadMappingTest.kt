// app/src/test/java/id/yomi/app/adapter/DownloadMappingTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.DownloadKind
import id.yomi.app.contract.PartStateKind
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.db.entity.PartStateEntity
import id.yomi.app.download.manager.LiveSnapshot
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.PartStatus
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import id.yomi.app.contract.DownloadStatus as K

class DownloadMappingTest {

    private fun task(
        status: DownloadStatus,
        type: DownloadType = DownloadType.HTTP_RANGE,
        done: Long = 0,
        total: Long? = null,
        error: String? = null,
        pending: String? = null,
        finalUri: String? = null,
        completedAt: Long? = null,
    ) = DownloadTaskEntity(
        id = 7, episodeId = "kisskh//ep/1", seriesId = "kisskh//drama/1", seriesTitle = "Drama", episodeLabel = "Eps 1",
        type = type, mediaUrl = "https://a.b/film.mp4", status = status, queueOrder = 1,
        seriesFolder = "Drama", fileName = "Drama - Eps 1", outputExtension = "mkv",
        bytesDone = done, bytesTotal = total, errorMessage = error, pendingDecision = pending, finalUri = finalUri,
        sourceName = "KissKH", providerName = "Server A", createdAtMillis = 1L, updatedAtMillis = 50L,
        completedAtMillis = completedAt,
    )

    private fun part(i: Int, st: PartStatus, start: Long = -1, end: Long = -1, done: Long = 0) =
        PartStateEntity(trackId = 1, partIndex = i, rangeStart = start, rangeEnd = end, bytesDone = done, status = st)

    @Test fun `id seri unduhan diubah ke id pustaka dan sebaliknya`() {
        assertEquals("kisskh:/drama/1", DownloadMapping.libraryIdOf("kisskh//drama/1"))
        assertEquals("kisskh//drama/1", DownloadMapping.downloadSeriesIdOf("kisskh:/drama/1"))
        assertEquals("tanpa-pemisah", DownloadMapping.libraryIdOf("tanpa-pemisah"))
    }

    @Test fun `status dibatalkan tidak punya padanan`() {
        assertNull(DownloadMapping.statusOf(DownloadStatus.CANCELED))
        assertEquals(K.MERGING, DownloadMapping.statusOf(DownloadStatus.MERGING))
        assertNull(DownloadMapping.taskState(task(DownloadStatus.CANCELED), null, 1))
    }

    @Test fun `berjalan memakai angka hidup dan punya kecepatan`() {
        val s = DownloadMapping.taskState(
            task(DownloadStatus.RUNNING, done = 100, total = 1000),
            LiveSnapshot(bytesDone = 500, bytesTotal = 1000, speedBytesPerSec = 2048, etaSeconds = 9),
            3,
        )!!
        assertEquals(50, s.percent)
        assertEquals(500L, s.bytesDone)
        assertEquals(2048L, s.speedBytesPerSec)
        assertEquals(9L, s.etaSeconds)
        assertEquals(3, s.queuePosition)
        assertEquals("7", s.id.value)
        assertEquals("kisskh:/drama/1", s.seriesId.value)
        assertEquals("kisskh//ep/1", s.episodeId.value)
    }

    @Test fun `dijeda memakai angka tersimpan tanpa kecepatan`() {
        val s = DownloadMapping.taskState(
            task(DownloadStatus.PAUSED, done = 250, total = 1000),
            LiveSnapshot(bytesDone = 900, bytesTotal = 1000, speedBytesPerSec = 5, etaSeconds = 1),
            1,
        )!!
        assertEquals(25, s.percent)
        assertEquals(0L, s.speedBytesPerSec)
        assertNull(s.etaSeconds)
    }

    @Test fun `selesai selalu 100 persen`() {
        assertEquals(100, DownloadMapping.taskState(task(DownloadStatus.COMPLETED, done = 5, total = 10), null, 1)!!.percent)
    }

    @Test fun `gagal membawa pesan dan tanpa pesan diberi teks bawaan`() {
        assertEquals("Link mati", DownloadMapping.taskState(task(DownloadStatus.FAILED, error = "Link mati"), null, 1)!!.error)
        assertEquals("Gagal tanpa pesan", DownloadMapping.reasonOf(task(DownloadStatus.FAILED)))
    }

    @Test fun `jeda menunggu keputusan audio atau subtitle membawa pertanyaan`() {
        assertEquals("Audio bermasalah. Lanjutkan tanpa audio?", DownloadMapping.reasonOf(task(DownloadStatus.PAUSED, pending = "AUDIO")))
        assertEquals("Subtitle bermasalah. Lanjutkan tanpa subtitle?", DownloadMapping.reasonOf(task(DownloadStatus.PAUSED, pending = "SUBTITLE")))
        assertEquals("Subtitle mati", DownloadMapping.reasonOf(task(DownloadStatus.PAUSED, pending = "SUBTITLE", error = "Subtitle mati")))
    }

    @Test fun `jeda biasa tanpa alasan tidak punya pesan, dengan alasan membawanya`() {
        assertNull(DownloadMapping.reasonOf(task(DownloadStatus.PAUSED)))
        assertEquals("Ruang habis", DownloadMapping.reasonOf(task(DownloadStatus.PAUSED, error = "Ruang habis")))
        assertNull(DownloadMapping.reasonOf(task(DownloadStatus.RUNNING, error = "sisa lama")))
    }

    @Test fun `antre menunggu Wi-Fi membawa alasan, hanya saat antre`() {
        assertEquals("Menunggu Wi-Fi", DownloadMapping.taskState(task(DownloadStatus.QUEUED), null, 1, waitingForWifi = true)!!.error)
        assertNull(DownloadMapping.taskState(task(DownloadStatus.QUEUED), null, 1, waitingForWifi = false)!!.error)
        assertNull(DownloadMapping.taskState(task(DownloadStatus.RUNNING), null, 1, waitingForWifi = true)!!.error)
        assertEquals("Menunggu Wi-Fi", DownloadMapping.detail(task(DownloadStatus.QUEUED), null, 1, emptyList(), waitingForWifi = true)!!.task.error)
    }

    @Test fun `selesai memakai ekstensi huruf besar dan waktu selesai`() {
        val c = DownloadMapping.completed(task(DownloadStatus.COMPLETED, done = 10, total = 10, finalUri = "content://x", completedAt = 900), true)
        assertEquals("MKV", c.format)
        assertEquals(900L, c.completedAtMillis)
        assertEquals(10L, c.sizeBytes)
        assertTrue(c.fileExists)
        assertEquals("content://x", c.fileUri)
        assertEquals("KissKH", c.sourceName)
        val noTime = DownloadMapping.completed(task(DownloadStatus.COMPLETED), false)
        assertEquals(50L, noTime.completedAtMillis)
        assertFalse(noTime.fileExists)
    }

    @Test fun `kelompok selesai hanya yang selesai dan mengecek file per uri`() {
        val utc = TimeZone.getTimeZone("UTC")
        val a = task(DownloadStatus.COMPLETED, finalUri = "u1", completedAt = 1_000L)
        val b = task(DownloadStatus.QUEUED)
        val g = DownloadMapping.completedGroups(listOf(a, b), { it == "u1" }, utc)
        assertEquals(1, g.size)
        assertEquals(1, g[0].items.size)
        assertTrue(g[0].items[0].fileExists)
        assertTrue(DownloadMapping.completedGroups(listOf(b), { true }, utc).isEmpty())
    }

    @Test fun `jenis unduhan`() {
        assertEquals(DownloadKind.HLS, DownloadMapping.kindOf(DownloadType.HLS_MASTER))
        assertEquals(DownloadKind.HLS, DownloadMapping.kindOf(DownloadType.HLS_MEDIA))
        assertEquals(DownloadKind.HTTP_RANGE, DownloadMapping.kindOf(DownloadType.HTTP_RANGE))
        assertEquals(DownloadKind.HTTP_SINGLE, DownloadMapping.kindOf(DownloadType.HTTP_SINGLE))
    }

    @Test fun `rincian http menampilkan koneksi aktif dan gagal saja`() {
        val parts = listOf(
            part(0, PartStatus.DONE, 0, 99, 100),
            part(1, PartStatus.RUNNING, 100, 199, 30),
            part(2, PartStatus.FAILED, 200, 249, 0),
            part(3, PartStatus.PENDING, 250, 299),
        )
        val d = DownloadMapping.detail(task(DownloadStatus.RUNNING, total = 300), null, 1, parts)!!
        assertEquals(DownloadKind.HTTP_RANGE, d.kind)
        assertNull(d.segments)
        assertEquals("Drama - Eps 1.mkv", d.fileName)
        assertEquals(listOf(1, 2), d.connections.map { it.index })
        assertEquals(100L, d.connections[0].bytesTotal)
        assertEquals(50L, d.connections[1].bytesTotal)
        assertEquals(PartStateKind.FAILED, d.connections[1].state)
    }

    @Test fun `rincian http tanpa rentang memakai total task`() {
        val d = DownloadMapping.detail(
            task(DownloadStatus.RUNNING, type = DownloadType.HTTP_SINGLE, total = 777),
            null, 1, listOf(part(0, PartStatus.RUNNING, done = 5)),
        )!!
        assertEquals(777L, d.connections.single().bytesTotal)
    }

    @Test fun `rincian hls menampilkan peta segmen tanpa koneksi`() {
        val parts = listOf(part(0, PartStatus.DONE), part(1, PartStatus.DONE), part(2, PartStatus.RUNNING), part(3, PartStatus.FAILED), part(4, PartStatus.PENDING))
        val d = DownloadMapping.detail(task(DownloadStatus.RUNNING, type = DownloadType.HLS_MEDIA), null, 1, parts)!!
        assertEquals(DownloadKind.HLS, d.kind)
        assertTrue(d.connections.isEmpty())
        val s = d.segments!!
        assertEquals(5, s.total); assertEquals(2, s.done); assertEquals(1, s.running); assertEquals(1, s.failed)
        assertEquals(PartStateKind.RUNNING, s.map[2])
        assertTrue(s.active.isEmpty())
    }

    @Test fun `rincian hls tanpa bagian belum punya ringkasan`() {
        assertNull(DownloadMapping.detail(task(DownloadStatus.QUEUED, type = DownloadType.HLS_MASTER), null, 1, emptyList())!!.segments)
    }

    @Test fun `rincian task dibatalkan kosong`() {
        assertNull(DownloadMapping.detail(task(DownloadStatus.CANCELED), null, 1, emptyList()))
    }

    @Test fun `tombol lanjut tanpa hanya untuk jeda menunggu keputusan`() {
        assertEquals("Lanjut tanpa audio", DownloadMapping.skipLabelOf(task(DownloadStatus.PAUSED, pending = "AUDIO")))
        assertEquals("Lanjut tanpa subtitle", DownloadMapping.skipLabelOf(task(DownloadStatus.PAUSED, pending = "SUBTITLE")))
        assertNull(DownloadMapping.skipLabelOf(task(DownloadStatus.PAUSED)))
        assertNull(DownloadMapping.skipLabelOf(task(DownloadStatus.PAUSED, error = "Ruang habis")))
        assertNull(DownloadMapping.skipLabelOf(task(DownloadStatus.RUNNING, pending = "AUDIO")))
        assertNull(DownloadMapping.skipLabelOf(task(DownloadStatus.FAILED, pending = "SUBTITLE")))
    }

    @Test fun `keadaan antrean membawa tombol lanjut tanpa`() {
        val waiting = DownloadMapping.taskState(task(DownloadStatus.PAUSED, pending = "SUBTITLE"), null, 1)!!
        assertEquals("Lanjut tanpa subtitle", waiting.skipLabel)
        assertEquals("Subtitle bermasalah. Lanjutkan tanpa subtitle?", waiting.error)
        assertNull(DownloadMapping.taskState(task(DownloadStatus.PAUSED), null, 1)!!.skipLabel)
        assertNull(DownloadMapping.taskState(task(DownloadStatus.QUEUED), null, 1)!!.skipLabel)
    }
}
