// app/src/test/java/id/yomi/app/download/repository/TaskMappersTest.kt
package id.yomi.app.download.repository

import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import id.yomi.app.contract.DownloadStatus as UiStatus

class TaskMappersTest {

    private val jakarta: TimeZone = TimeZone.getTimeZone("GMT+07:00")

    private fun task(
        id: Long,
        status: DownloadStatus = DownloadStatus.QUEUED,
        order: Long = id,
        episodeId: String = "ep$id",
        bytesDone: Long = 0,
        bytesTotal: Long? = null,
        completedAt: Long? = null,
        error: String? = null,
    ) = DownloadTaskEntity(
        id = id,
        episodeId = episodeId,
        seriesId = "src:1",
        seriesTitle = "Judul",
        episodeLabel = "E" + id.toString().padStart(2, '0'),
        type = DownloadType.HTTP_RANGE,
        mediaUrl = "https://example.com/v.mp4",
        status = status,
        queueOrder = order,
        errorMessage = error,
        seriesFolder = "Judul",
        fileName = "Judul - E01.mp4",
        outputExtension = "mp4",
        bytesDone = bytesDone,
        bytesTotal = bytesTotal,
        createdAtMillis = 1_000L,
        updatedAtMillis = 2_000L,
        completedAtMillis = completedAt,
        providerName = "doodstream",
        linkExpiresAtMillis = 99_000L,
        finalUri = "/storage/Yomi/download/Judul/Judul - E01.mp4",
        sourceName = "KissKH",
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(jakarta).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    // ------------------------------------------------------------ status

    @Test
    fun `status internal dipetakan ke kontrak dan CANCELED tidak punya padanan`() {
        assertEquals(UiStatus.QUEUED, TaskMappers.uiStatus(DownloadStatus.QUEUED))
        assertEquals(UiStatus.RUNNING, TaskMappers.uiStatus(DownloadStatus.RUNNING))
        assertEquals(UiStatus.MERGING, TaskMappers.uiStatus(DownloadStatus.MERGING))
        assertEquals(UiStatus.PAUSED, TaskMappers.uiStatus(DownloadStatus.PAUSED))
        assertEquals(UiStatus.COMPLETED, TaskMappers.uiStatus(DownloadStatus.COMPLETED))
        assertEquals(UiStatus.FAILED, TaskMappers.uiStatus(DownloadStatus.FAILED))
        assertNull(TaskMappers.uiStatus(DownloadStatus.CANCELED))
    }

    @Test
    fun `semua status internal punya status ikon episode`() {
        assertEquals(EpisodeDownloadState.DOWNLOADING, TaskMappers.episodeState(DownloadStatus.RUNNING))
        assertEquals(EpisodeDownloadState.NONE, TaskMappers.episodeState(DownloadStatus.CANCELED))
        DownloadStatus.values().forEach { TaskMappers.episodeState(it) }
    }

    // ------------------------------------------------------------ persen

    @Test
    fun `persen dibulatkan ke bawah dan dibatasi 0 sampai 100`() {
        assertEquals(0, TaskMappers.percentOf(0, 100))
        assertEquals(50, TaskMappers.percentOf(50, 100))
        assertEquals(33, TaskMappers.percentOf(1, 3))
        assertEquals(99, TaskMappers.percentOf(999, 1000))
        assertEquals(100, TaskMappers.percentOf(100, 100))
        assertEquals(100, TaskMappers.percentOf(150, 100))
        assertEquals(0, TaskMappers.percentOf(-5, 100))
    }

    @Test
    fun `total tidak diketahui atau nol menghasilkan nol persen`() {
        assertEquals(0, TaskMappers.percentOf(500, null))
        assertEquals(0, TaskMappers.percentOf(500, 0))
        assertEquals(0, TaskMappers.percentOf(500, -1))
    }

    @Test
    fun `persen aman untuk file sangat besar`() {
        val total = 50L * 1024 * 1024 * 1024
        assertEquals(50, TaskMappers.percentOf(total / 2, total))
    }

    // ------------------------------------------------------------ episode dan antrean

    @Test
    fun `task terbaru per episode menang dan CANCELED diabaikan`() {
        val tasks = listOf(
            task(1, DownloadStatus.FAILED, episodeId = "a"),
            task(5, DownloadStatus.RUNNING, episodeId = "a"),
            task(3, DownloadStatus.COMPLETED, episodeId = "b"),
            task(9, DownloadStatus.CANCELED, episodeId = "b"),
        )
        val latest = TaskMappers.latestPerEpisode(tasks)
        assertEquals(5L, latest["a"]!!.id)
        assertEquals(3L, latest["b"]!!.id)
        assertEquals(2, latest.size)
    }

    @Test
    fun `episode yang semua task-nya CANCELED tidak muncul`() {
        assertTrue(TaskMappers.latestPerEpisode(listOf(task(1, DownloadStatus.CANCELED))).isEmpty())
    }

    @Test
    fun `nomor urut tampilan mulai dari satu menurut queueOrder lalu id`() {
        val tasks = listOf(task(1, order = 30), task(2, order = 10), task(3, order = 10), task(4, order = 20))
        val positions = TaskMappers.queuePositions(tasks)
        assertEquals(1, positions[2L])
        assertEquals(2, positions[3L])
        assertEquals(3, positions[4L])
        assertEquals(4, positions[1L])
    }

    // ------------------------------------------------------------ TaskState

    @Test
    fun `task berjalan membawa kecepatan sisa waktu dan persen dari byte`() {
        val state = TaskMappers.toTaskState(
            task(7, DownloadStatus.RUNNING, bytesDone = 250, bytesTotal = 1000),
            queuePosition = 2, speedBytesPerSec = 1_500_000, etaSeconds = 42,
        )!!
        assertEquals("7", state.id.value)
        assertEquals("ep7", state.episodeId.value)
        assertEquals(UiStatus.RUNNING, state.status)
        assertEquals(25, state.percent)
        assertEquals(1_500_000L, state.speedBytesPerSec)
        assertEquals(42L, state.etaSeconds)
        assertEquals(2, state.queuePosition)
        assertEquals("doodstream", state.providerName)
        assertEquals(99_000L, state.linkExpiresAtMillis)
    }

    @Test
    fun `selain berjalan kecepatan dan sisa waktu dipaksa kosong`() {
        val state = TaskMappers.toTaskState(
            task(1, DownloadStatus.PAUSED, bytesDone = 10, bytesTotal = 100),
            queuePosition = 1, speedBytesPerSec = 999, etaSeconds = 5,
        )!!
        assertEquals(0L, state.speedBytesPerSec)
        assertNull(state.etaSeconds)
        assertEquals(10, state.percent)
    }

    @Test
    fun `pesan galat hanya muncul bila FAILED`() {
        val failed = TaskMappers.toTaskState(task(1, DownloadStatus.FAILED, error = "Link kedaluwarsa"), 1)!!
        assertEquals("Link kedaluwarsa", failed.error)
        val paused = TaskMappers.toTaskState(task(2, DownloadStatus.PAUSED, error = "sisa lama"), 1)!!
        assertNull(paused.error)
    }

    @Test
    fun `persen yang diberikan pemanggil mengalahkan perhitungan byte dan COMPLETED selalu 100`() {
        val hls = TaskMappers.toTaskState(task(1, DownloadStatus.RUNNING, bytesDone = 0, bytesTotal = null), 1, percent = 64)!!
        assertEquals(64, hls.percent)
        val done = TaskMappers.toTaskState(task(2, DownloadStatus.COMPLETED, bytesDone = 5, bytesTotal = null), 1)!!
        assertEquals(100, done.percent)
    }

    @Test
    fun `task CANCELED tidak menjadi TaskState`() {
        assertNull(TaskMappers.toTaskState(task(1, DownloadStatus.CANCELED), 1))
    }

    @Test
    fun `kecepatan negatif dari pemanggil dijadikan nol`() {
        val state = TaskMappers.toTaskState(task(1, DownloadStatus.RUNNING), 1, speedBytesPerSec = -5)!!
        assertEquals(0L, state.speedBytesPerSec)
    }

    // ------------------------------------------------------------ CompletedDownload

    @Test
    fun `task selesai menjadi baris Selesai lengkap`() {
        val done = TaskMappers.toCompleted(
            task(3, DownloadStatus.COMPLETED, bytesDone = 900, bytesTotal = 1000, completedAt = 5_000), fileExists = true,
        )!!
        assertEquals("3", done.taskId.value)
        assertEquals(1000L, done.sizeBytes)
        assertEquals("mp4", done.format)
        assertEquals("KissKH", done.sourceName)
        assertEquals(5_000L, done.completedAtMillis)
        assertTrue(done.fileExists)
        assertEquals("/storage/Yomi/download/Judul/Judul - E01.mp4", done.fileUri)
    }

    @Test
    fun `ukuran memakai bytesDone bila total kosong dan waktu memakai updatedAt bila completedAt kosong`() {
        val done = TaskMappers.toCompleted(task(1, DownloadStatus.COMPLETED, bytesDone = 777), fileExists = false)!!
        assertEquals(777L, done.sizeBytes)
        assertEquals(2_000L, done.completedAtMillis)
        assertEquals(false, done.fileExists)
    }

    @Test
    fun `task yang belum selesai bukan baris Selesai`() {
        assertNull(TaskMappers.toCompleted(task(1, DownloadStatus.RUNNING), true))
        assertNull(TaskMappers.toCompleted(task(1, DownloadStatus.FAILED), true))
    }

    // ------------------------------------------------------------ pengelompokan hari

    @Test
    fun `awal hari memakai zona waktu yang diberikan`() {
        val noon = at(2026, 11, 30, 12, 0)
        assertEquals(at(2026, 11, 30, 0, 0), TaskMappers.dayStartMillis(noon, jakarta))
        assertEquals(at(2026, 11, 30, 0, 0), TaskMappers.dayStartMillis(at(2026, 11, 30, 23, 59), jakarta))
    }

    @Test
    fun `batas tengah malam memisahkan dua hari`() {
        val late = at(2026, 11, 29, 23, 59)
        val early = at(2026, 11, 30, 0, 0)
        assertTrue(TaskMappers.dayStartMillis(late, jakarta) < TaskMappers.dayStartMillis(early, jakarta))
    }

    @Test
    fun `selesai dikelompokkan per hari dengan hari dan isi terbaru dulu`() {
        fun done(id: Long, whenMillis: Long) =
            TaskMappers.toCompleted(task(id, DownloadStatus.COMPLETED, bytesDone = 1, completedAt = whenMillis), true)!!

        val items = listOf(
            done(1, at(2026, 11, 29, 9, 0)),
            done(2, at(2026, 11, 30, 8, 0)),
            done(3, at(2026, 11, 30, 20, 0)),
            done(4, at(2026, 11, 29, 23, 59)),
        )
        val groups = TaskMappers.groupCompletedByDay(items, jakarta)
        assertEquals(2, groups.size)
        assertEquals(at(2026, 11, 30, 0, 0), groups[0].dayStartMillis)
        assertEquals(listOf("3", "2"), groups[0].items.map { it.taskId.value })
        assertEquals(at(2026, 11, 29, 0, 0), groups[1].dayStartMillis)
        assertEquals(listOf("4", "1"), groups[1].items.map { it.taskId.value })
    }

    @Test
    fun `daftar kosong tidak menghasilkan kelompok`() {
        assertNotNull(TaskMappers.groupCompletedByDay(emptyList(), jakarta))
        assertTrue(TaskMappers.groupCompletedByDay(emptyList(), jakarta).isEmpty())
    }
}
