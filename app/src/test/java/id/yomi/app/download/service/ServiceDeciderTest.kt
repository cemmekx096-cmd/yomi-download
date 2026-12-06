// app/src/test/java/id/yomi/app/download/service/ServiceDeciderTest.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceDeciderTest {

    private val grace = 1_000L

    @Test fun `ada tugas berjalan, antre, atau menggabungkan membuat layanan jalan`() {
        for (s in listOf(DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.MERGING)) {
            val d = ServiceDecider(grace)
            assertTrue("$s", d.shouldRun(listOf(info(status = s)), 100_000))
            assertTrue("$s lama", d.shouldRun(listOf(info(status = s)), 900_000))
        }
    }

    @Test fun `tanpa pekerjaan layanan jalan selama masa tunggu lalu berhenti`() {
        val d = ServiceDecider(grace)
        assertTrue(d.shouldRun(emptyList(), 0))
        assertTrue(d.shouldRun(emptyList(), 999))
        assertFalse(d.shouldRun(emptyList(), 1_000))
        assertFalse(d.shouldRun(emptyList(), 5_000))
    }

    @Test fun `dijeda gagal dan menunggu pilihan tidak menahan layanan`() {
        val d = ServiceDecider(grace)
        val idle = listOf(
            info(1, DownloadStatus.PAUSED),
            info(2, DownloadStatus.FAILED),
            info(3, DownloadStatus.PAUSED, pending = TrackKind.AUDIO),
        )
        assertTrue(d.shouldRun(idle, 0))
        assertFalse(d.shouldRun(idle, 2_000))
    }

    @Test fun `pekerjaan baru mengulang hitungan masa tunggu`() {
        val d = ServiceDecider(grace)
        assertTrue(d.shouldRun(emptyList(), 0))
        assertFalse(d.shouldRun(emptyList(), 1_500))
        assertTrue(d.shouldRun(listOf(info()), 2_000))
        // menganggur lagi: masa tunggu dihitung dari sini, bukan dari yang lama
        assertTrue(d.shouldRun(emptyList(), 2_100))
        assertTrue(d.shouldRun(emptyList(), 3_000))
        assertFalse(d.shouldRun(emptyList(), 3_100))
    }

    @Test fun `reset memulai masa tunggu dari nol`() {
        val d = ServiceDecider(grace)
        assertTrue(d.shouldRun(emptyList(), 0))
        assertFalse(d.shouldRun(emptyList(), 5_000))
        d.reset()
        assertTrue(d.shouldRun(emptyList(), 6_000))
    }

    @Test fun `isBusy`() {
        assertTrue(ServiceDecider.isBusy(DownloadStatus.QUEUED))
        assertFalse(ServiceDecider.isBusy(DownloadStatus.PAUSED))
        assertFalse(ServiceDecider.isBusy(DownloadStatus.FAILED))
    }
}
