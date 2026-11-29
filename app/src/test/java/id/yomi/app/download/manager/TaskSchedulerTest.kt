// app/src/test/java/id/yomi/app/download/manager/TaskSchedulerTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadStatus.CANCELED
import id.yomi.app.download.model.DownloadStatus.COMPLETED
import id.yomi.app.download.model.DownloadStatus.FAILED
import id.yomi.app.download.model.DownloadStatus.MERGING
import id.yomi.app.download.model.DownloadStatus.PAUSED
import id.yomi.app.download.model.DownloadStatus.QUEUED
import id.yomi.app.download.model.DownloadStatus.RUNNING
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class TaskSchedulerTest {

    /** Membuat task dengan queueOrder = id, kecuali ditentukan lain. */
    private fun task(id: Long, status: DownloadStatus, order: Long = id) = SchedulableTask(id, status, order)

    @Test
    fun `empat episode dengan batas dua memulai dua pertama`() {
        val tasks = (1L..4L).map { task(it, QUEUED) }
        assertEquals(listOf(1L, 2L), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `episode satu selesai maka episode tiga langsung mulai`() {
        val tasks = listOf(task(1, COMPLETED), task(2, RUNNING), task(3, QUEUED), task(4, QUEUED))
        assertEquals(listOf(3L), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `episode dua dijeda maka episode empat langsung mulai`() {
        val tasks = listOf(task(1, COMPLETED), task(2, PAUSED), task(3, RUNNING), task(4, QUEUED))
        assertEquals(listOf(4L), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `episode dua gagal maka episode empat langsung mulai`() {
        val tasks = listOf(task(1, COMPLETED), task(2, FAILED), task(3, RUNNING), task(4, QUEUED))
        assertEquals(listOf(4L), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `task yang di-resume menunggu giliran lalu mendapat slot sesuai urutan lamanya`() {
        val full = listOf(task(2, QUEUED), task(3, RUNNING), task(4, RUNNING))
        assertEquals(emptyList<Long>(), TaskScheduler.pickToStart(full, 2))

        val afterOneFinished = listOf(task(2, QUEUED), task(3, COMPLETED), task(4, RUNNING), task(5, QUEUED))
        assertEquals(listOf(2L), TaskScheduler.pickToStart(afterOneFinished, 2))
    }

    @Test
    fun `urutan antrean memakai queueOrder bukan id`() {
        val tasks = listOf(task(1, QUEUED, order = 30), task(2, QUEUED, order = 10), task(3, QUEUED, order = 20))
        assertEquals(listOf(2L, 3L, 1L), TaskScheduler.pickToStart(tasks, 3))
    }

    @Test
    fun `queueOrder sama diselesaikan dengan id terkecil`() {
        val tasks = listOf(task(5, QUEUED, order = 1), task(3, QUEUED, order = 1), task(4, QUEUED, order = 1))
        assertEquals(listOf(3L, 4L), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `hasil tidak bergantung pada urutan daftar masukan`() {
        val tasks = (1L..6L).map { task(it, QUEUED) }
        assertEquals(
            TaskScheduler.pickToStart(tasks, 3),
            TaskScheduler.pickToStart(tasks.reversed(), 3),
        )
    }

    @Test
    fun `MERGING tidak menahan slot`() {
        val tasks = listOf(task(1, MERGING), task(2, QUEUED))
        assertEquals(listOf(2L), TaskScheduler.pickToStart(tasks, 1))
    }

    @Test
    fun `hanya QUEUED yang bisa dimulai`() {
        val tasks = listOf(task(1, PAUSED), task(2, FAILED), task(3, CANCELED), task(4, COMPLETED))
        assertEquals(emptyList<Long>(), TaskScheduler.pickToStart(tasks, 4))
    }

    @Test
    fun `batas diturunkan di bawah jumlah berjalan tidak menghentikan siapa pun`() {
        val tasks = listOf(task(1, RUNNING), task(2, RUNNING), task(3, RUNNING), task(4, QUEUED))
        assertEquals(emptyList<Long>(), TaskScheduler.pickToStart(tasks, 2))
    }

    @Test
    fun `batas dinaikkan langsung memulai tambahan sesuai urutan`() {
        val tasks = listOf(task(1, RUNNING)) + (2L..6L).map { task(it, QUEUED) }
        assertEquals(listOf(2L, 3L), TaskScheduler.pickToStart(tasks, 3))
    }

    @Test
    fun `tanpa task atau tanpa antrean hasilnya kosong`() {
        assertEquals(emptyList<Long>(), TaskScheduler.pickToStart(emptyList(), 2))
        assertEquals(emptyList<Long>(), TaskScheduler.pickToStart(listOf(task(1, RUNNING)), 2))
    }

    @Test
    fun `batas kurang dari satu ditolak`() {
        try {
            TaskScheduler.pickToStart(emptyList(), 0)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun `urutan yang diubah pengguna langsung berpengaruh`() {
        // task 3 dinaikkan ke paling atas (nomor urut 0)
        val tasks = listOf(task(1, QUEUED), task(2, QUEUED), task(3, QUEUED, order = 0))
        assertEquals(listOf(3L), TaskScheduler.pickToStart(tasks, 1))
    }
}
