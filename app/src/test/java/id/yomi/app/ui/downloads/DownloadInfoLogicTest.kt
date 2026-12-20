// path: app/src/test/java/id/yomi/app/ui/downloads/DownloadInfoLogicTest.kt
package id.yomi.app.ui.downloads

import id.yomi.app.contract.ConnectionInfo
import id.yomi.app.contract.DownloadKind
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.PartStateKind
import id.yomi.app.contract.SegmentProgress
import id.yomi.app.contract.SegmentSummary
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadInfoLogicTest {

    private fun task(status: DownloadStatus = DownloadStatus.RUNNING, percent: Int = 8, bytesDone: Long = 6_267_000L) = TaskState(
        id = TaskId("t"),
        episodeId = EpisodeId("e"),
        seriesId = SeriesId("s"),
        seriesTitle = "Judul",
        episodeLabel = "Episode 1",
        status = status,
        percent = percent,
        bytesDone = bytesDone,
        bytesTotal = 71_680_000L,
        speedBytesPerSec = 1_070_000L,
        etaSeconds = 61L,
        queuePosition = 1,
    )

    private fun httpDetail(connections: List<ConnectionInfo> = defaultConnections()) = TaskDetail(
        task = task(),
        fileName = "a.mp4",
        kind = DownloadKind.HTTP_RANGE,
        supportsResume = true,
        connections = connections,
        segments = null,
    )

    private fun defaultConnections() = listOf(
        ConnectionInfo(0, PartStateKind.RUNNING, 292, 1000),
        ConnectionInfo(1, PartStateKind.RUNNING, 500, 1000),
        ConnectionInfo(2, PartStateKind.DONE, 1000, 1000),
        ConnectionInfo(3, PartStateKind.PENDING, 0, 1000),
    )

    private fun hlsDetail(total: Int = 120, done: Int = 42, active: List<SegmentProgress>? = null): TaskDetail {
        val running = active ?: listOf(SegmentProgress(done, 10), SegmentProgress(done + 1, 55), SegmentProgress(done + 2, 70), SegmentProgress(done + 3, 99))
        return TaskDetail(
            task = task(),
            fileName = "b.mp4",
            kind = DownloadKind.HLS,
            supportsResume = true,
            connections = emptyList(),
            segments = SegmentSummary(
                total = total,
                done = done,
                running = running.size,
                failed = 0,
                map = List(total) { if (it < done) PartStateKind.DONE else PartStateKind.PENDING },
                active = running,
            ),
        )
    }

    // ---- aksi utama ----

    @Test
    fun infoPrimaryAction_sesuaiStatus() {
        assertEquals(InfoAction.PAUSE, infoPrimaryAction(DownloadStatus.RUNNING))
        assertEquals(InfoAction.PAUSE, infoPrimaryAction(DownloadStatus.QUEUED))
        assertEquals(InfoAction.RESUME, infoPrimaryAction(DownloadStatus.PAUSED))
        assertEquals(InfoAction.RETRY, infoPrimaryAction(DownloadStatus.FAILED))
        assertNull(infoPrimaryAction(DownloadStatus.MERGING))
        assertNull(infoPrimaryAction(DownloadStatus.COMPLETED))
    }

    // ---- ringkasan ----

    @Test
    fun percentOf_batas() {
        assertEquals(25, percentOf(50, 200))
        assertEquals(0, percentOf(5, 0))
        assertEquals(100, percentOf(500, 200))
        assertEquals(0, percentOf(-5, 200))
    }

    @Test
    fun downloadedSummary_byteDanPersen() {
        assertEquals("5.98 MiB (8%)", downloadedSummary(task(), Locale.US))
    }

    // ---- koneksi (file utuh) ----

    @Test
    fun partRows_koneksiSemuanyaTampil() {
        val rows = partRows(httpDetail())
        assertEquals(listOf("01", "02", "03", "04"), rows.map { it.label })
        assertEquals(listOf(29, 50, 100, 0), rows.map { it.percent })
        assertEquals(292L, rows[0].bytesDone)
        assertEquals(1000L, rows[0].bytesTotal)
    }

    @Test
    fun partRows_duaBelasKoneksiBerartiDuaBelasBaris() {
        val twelve = List(12) { ConnectionInfo(it, PartStateKind.RUNNING, 100L * it, 1000) }
        val detail = httpDetail(twelve)
        assertEquals(12, partRows(detail).size)
        assertEquals(12, stripCells(detail).size)
        assertEquals("12", partRows(detail).last().label)
    }

    @Test
    fun stripCells_koneksiMengikutiStatusDanPersen() {
        val cells = stripCells(httpDetail())
        assertEquals(
            listOf(PartStateKind.RUNNING, PartStateKind.RUNNING, PartStateKind.DONE, PartStateKind.PENDING),
            cells.map { it.state },
        )
        assertEquals(listOf(29, 50, 100, 0), cells.map { it.percent })
    }

    @Test
    fun hitungan_koneksi() {
        val detail = httpDetail()
        assertEquals(4, partCount(detail))
        assertEquals(2, activePartCount(detail))
    }

    // ---- segmen (HLS) ----

    @Test
    fun partRows_segmenHanyaYangSedangDiunduh() {
        val rows = partRows(hlsDetail())
        assertEquals(listOf("043", "044", "045", "046"), rows.map { it.label })
        assertEquals(listOf(10, 55, 70, 99), rows.map { it.percent })
        assertTrue(rows.all { it.state == PartStateKind.RUNNING })
        assertNull(rows[0].bytesDone)
    }

    @Test
    fun partRows_limaRatusSegmenTetapHanyaMenampilkanYangAktif() {
        val active = List(8) { SegmentProgress(200 + it, 5 + it * 10) }
        val detail = hlsDetail(total = 500, done = 200, active = active)
        assertEquals(8, partRows(detail).size)
        assertEquals(8, stripCells(detail).size)
        assertEquals("201", partRows(detail).first().label)
        assertEquals(8, partCount(detail))
    }

    @Test
    fun partRows_labelSegmenMengurutkanBerdasarkanIndeks() {
        val detail = hlsDetail(active = listOf(SegmentProgress(45, 1), SegmentProgress(43, 2), SegmentProgress(44, 3)))
        assertEquals(listOf("044", "045", "046"), partRows(detail).map { it.label })
    }

    @Test
    fun activeSegments_tanpaLaporanPersenDiperkirakanDariSegmenSelesai() {
        val detail = hlsDetail().let { it.copy(segments = it.segments!!.copy(active = emptyList(), running = 4)) }
        val rows = partRows(detail)
        assertEquals(listOf("043", "044", "045", "046"), rows.map { it.label })
        assertEquals(listOf(0, 0, 0, 0), rows.map { it.percent })
    }

    @Test
    fun stripCells_segmenSatuPerSegmenAktif() {
        val cells = stripCells(hlsDetail())
        assertEquals(listOf(10, 55, 70, 99), cells.map { it.percent })
        assertTrue(cells.all { it.state == PartStateKind.RUNNING })
    }

    @Test
    fun hitungan_segmen() {
        val detail = hlsDetail()
        assertEquals(4, partCount(detail))
        assertEquals(4, activePartCount(detail))
    }

    @Test
    fun tidakAdaYangAktif_daftarSegmenKosong() {
        val detail = hlsDetail(active = emptyList()).let { it.copy(segments = it.segments!!.copy(running = 0)) }
        assertTrue(partRows(detail).isEmpty())
        assertTrue(stripCells(detail).isEmpty())
    }
}
