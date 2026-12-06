// app/src/test/java/id/yomi/app/download/service/ProgressNoticesTest.kt
package id.yomi.app.download.service

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressNoticesTest {

    @Test fun `tanpa tugas`() {
        val n = ProgressNotices.build(emptyList())
        assertEquals("Yomi", n.title)
        assertEquals("Tidak ada unduhan berjalan", n.text)
        assertFalse(n.canPauseAll)
        assertFalse(n.canResumeAll)
        assertFalse(n.indeterminate)
    }

    @Test fun `satu tugas berjalan menampilkan judul persen kecepatan dan sisa waktu`() {
        val n = ProgressNotices.build(listOf(info(done = 450, total = 1000, speed = 2048, eta = 30)))
        assertEquals("Judul - E01", n.title)
        assertEquals("45% · 2,0 KB/s · sisa 30 dtk", n.text)
        assertEquals(45, n.percent)
        assertFalse(n.indeterminate)
        assertTrue(n.canPauseAll)
    }

    @Test fun `fase ditampilkan di depan`() {
        val n = ProgressNotices.build(listOf(info(done = 10, total = 100, speed = 1024, phase = "Audio")))
        assertEquals("Audio · 10% · 1,0 KB/s", n.text)
    }

    @Test fun `tanpa ukuran bar tak tentu dan tanpa persen`() {
        val n = ProgressNotices.build(listOf(info(done = 10, total = null, speed = 1024)))
        assertTrue(n.indeterminate)
        assertEquals("1,0 KB/s", n.text)
    }

    @Test fun `tanpa angka apa pun teksnya tetap ada`() {
        val n = ProgressNotices.build(listOf(info(done = 0, total = null, speed = 0)))
        assertEquals("Mengunduh…", n.text)
    }

    @Test fun `menggabungkan`() {
        val n = ProgressNotices.build(listOf(info(status = DownloadStatus.MERGING, done = 100, total = 100)))
        assertEquals("Menggabungkan file…", n.text)
        assertTrue(n.indeterminate)
    }

    @Test fun `beberapa tugas menjumlahkan kecepatan dan persen`() {
        val n = ProgressNotices.build(
            listOf(
                info(1, done = 100, total = 200, speed = 1024),
                info(2, done = 300, total = 600, speed = 1024),
                info(3, done = 0, total = null, speed = 1024),
            ),
        )
        assertEquals("Mengunduh 3 unduhan", n.title)
        // yang ukurannya diketahui: 400 dari 800
        assertEquals(50, n.percent)
        assertFalse(n.indeterminate)
        assertEquals("50% · 3,0 KB/s", n.text)
    }

    @Test fun `persen tidak melewati 100 walau byte melebihi total`() {
        val n = ProgressNotices.build(listOf(info(done = 500, total = 100)))
        assertEquals(100, n.percent)
    }

    @Test fun `jumlah antre dan menunggu pilihan di ekor teks`() {
        val n = ProgressNotices.build(
            listOf(
                info(1, done = 50, total = 100, speed = 0),
                info(2, DownloadStatus.QUEUED),
                info(3, DownloadStatus.QUEUED),
                info(4, DownloadStatus.PAUSED, pending = TrackKind.SUBTITLE),
            ),
        )
        assertEquals("50% · 2 antre · 1 menunggu pilihanmu", n.text)
        assertFalse(n.canResumeAll)
    }

    @Test fun `hanya antre menampilkan menyiapkan`() {
        val n = ProgressNotices.build(listOf(info(1, DownloadStatus.QUEUED)))
        assertEquals("Menyiapkan unduhan", n.text)
        assertTrue(n.indeterminate)
        assertTrue(n.canPauseAll)
    }

    @Test fun `hanya menunggu pilihan menyebutnya saat menganggur`() {
        val n = ProgressNotices.build(listOf(info(1, DownloadStatus.PAUSED, pending = TrackKind.AUDIO)))
        assertEquals("Tidak ada unduhan berjalan · 1 menunggu pilihanmu", n.text)
        assertFalse(n.canResumeAll)
        assertFalse(n.canPauseAll)
    }

    @Test fun `jeda biasa membuat Lanjut semua tersedia`() {
        val n = ProgressNotices.build(listOf(info(1, DownloadStatus.PAUSED, error = "Ruang habis")))
        assertTrue(n.canResumeAll)
        assertFalse(n.canPauseAll)
    }

    @Test fun `judul kosong memakai nama app`() {
        val n = ProgressNotices.build(listOf(info(title = "", done = 1, total = 10)))
        assertEquals("Yomi", n.title)
    }
}
