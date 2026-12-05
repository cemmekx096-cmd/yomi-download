// app/src/test/java/id/yomi/app/download/repository/TaskFactoryTest.kt
package id.yomi.app.download.repository

import id.yomi.app.download.db.HeaderCodec
import id.yomi.app.download.db.StringListCodec
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.tracks.TrackSpec
import id.yomi.app.download.storage.StoragePaths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TaskFactoryTest {

    private fun newTask(
        episodeNumber: Float? = 1f,
        extension: String = "mp4",
        start: Boolean = true,
        mediaUrl: String = "https://example.com/v.mp4",
        history: Boolean = true,
    ) = NewTask(
        episodeId = "src:1:ep1",
        seriesId = "src:1",
        seriesTitle = "Love on the Menu",
        episodeNumber = episodeNumber,
        episodeTitle = "Pilot",
        coverUrl = "https://example.com/c.jpg",
        sourceName = "KissKH",
        providerId = "doodstream",
        providerName = "Doodstream",
        type = DownloadType.HTTP_RANGE,
        mediaUrl = mediaUrl,
        headers = mapOf("Referer" to "https://example.com/", "User-Agent" to "UA/1.0"),
        videoVariantId = "720p",
        audioIds = listOf("ja", "id"),
        subtitleIds = listOf("sub-id"),
        outputExtension = extension,
        linkExpiresAtMillis = 123_456L,
        recordInHistory = history,
        startImmediately = start,
    )

    private fun paths(task: NewTask = newTask()) =
        StoragePaths.planPaths(task.seriesTitle, task.episodeNumber, task.episodeTitle, task.outputExtension, emptyList(), 0L)

    private fun build(task: NewTask = newTask(), order: Long = 5L, now: Long = 1_000L) =
        TaskFactory.build(task, paths(task), order, now)

    @Test
    fun `semua kolom dipetakan dari permintaan`() {
        val entity = build()
        assertEquals("src:1:ep1", entity.episodeId)
        assertEquals("src:1", entity.seriesId)
        assertEquals("Love on the Menu", entity.seriesTitle)
        assertEquals("E01", entity.episodeLabel)
        assertEquals(1f, entity.episodeNumber)
        assertEquals("Pilot", entity.episodeTitle)
        assertEquals("KissKH", entity.sourceName)
        assertEquals("doodstream", entity.providerId)
        assertEquals("Doodstream", entity.providerName)
        assertEquals(DownloadType.HTTP_RANGE, entity.type)
        assertEquals("https://example.com/v.mp4", entity.mediaUrl)
        assertEquals("720p", entity.videoVariantId)
        assertEquals(123_456L, entity.linkExpiresAtMillis)
        assertEquals(5L, entity.queueOrder)
    }

    @Test
    fun `header dan daftar id dikodekan dan bisa dibaca kembali`() {
        val entity = build()
        assertEquals(mapOf("Referer" to "https://example.com/", "User-Agent" to "UA/1.0"), entity.headerMap())
        assertEquals(listOf("ja", "id"), entity.audioIdList())
        assertEquals(listOf("sub-id"), entity.subtitleIdList())
        assertEquals(HeaderCodec.encode(entity.headerMap()), entity.headers)
        assertEquals(StringListCodec.encode(listOf("ja", "id")), entity.audioIds)
    }

    @Test
    fun `path tujuan memakai hasil rencana dan tempDir kosong sampai id diketahui`() {
        val entity = build()
        assertEquals("Love on the Menu", entity.seriesFolder)
        assertEquals("Love on the Menu - E01.mp4", entity.fileName)
        assertEquals("", entity.tempDir)
        assertEquals(0L, entity.id)
    }

    @Test
    fun `withTempDir mengisi id dan folder sementara`() {
        val filled = TaskFactory.withTempDir(build(), 42L)
        assertEquals(42L, filled.id)
        assertEquals("tmp/42", filled.tempDir)
    }

    @Test
    fun `task dimulai antre atau dijeda sesuai sakelar mulai unduh`() {
        assertEquals(DownloadStatus.QUEUED, build(newTask(start = true)).status)
        assertEquals(DownloadStatus.PAUSED, build(newTask(start = false)).status)
    }

    @Test
    fun `nilai awal progres dan percobaan nol`() {
        val entity = build()
        assertEquals(0L, entity.bytesDone)
        assertNull(entity.bytesTotal)
        assertEquals(0, entity.retryCount)
        assertNull(entity.errorMessage)
        assertNull(entity.finalUri)
        assertNull(entity.completedAtMillis)
        assertEquals(false, entity.supportsResume)
    }

    @Test
    fun `waktu dibuat dan diubah sama dengan waktu sekarang`() {
        val entity = build(now = 777L)
        assertEquals(777L, entity.createdAtMillis)
        assertEquals(777L, entity.updatedAtMillis)
    }

    @Test
    fun `ekstensi dibersihkan`() {
        assertEquals("mkv", build(newTask(extension = ".MKV")).outputExtension)
    }

    @Test
    fun `mode penyamaran membawa recordInHistory false`() {
        assertEquals(false, build(newTask(history = false)).recordInHistory)
        assertTrue(build(newTask(history = true)).recordInHistory)
    }

    @Test
    fun `nomor episode kosong memakai judul episode sebagai label`() {
        val task = newTask(episodeNumber = null)
        assertEquals("Pilot", TaskFactory.build(task, paths(task), 1L, 1L).episodeLabel)
    }

    @Test
    fun `id dan url kosong ditolak`() {
        try {
            build(newTask(mediaUrl = "  "))
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
        try {
            val blank = newTask().copy(episodeId = "")
            TaskFactory.build(blank, paths(blank), 1L, 1L)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
        try {
            val blank = newTask().copy(seriesId = " ")
            TaskFactory.build(blank, paths(blank), 1L, 1L)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun `track tambahan dikodekan dan bisa dibaca kembali`() {
        val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m3u8", true, "ts")
        val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")
        val entity = build(newTask().copy(extraTracks = listOf(audio, sub)))
        assertEquals(listOf(audio, sub), entity.extraTrackList())
    }

    @Test
    fun `tanpa track tambahan kolomnya kosong dan tanpa peringatan`() {
        val entity = build()
        assertEquals("", entity.extraTracks)
        assertTrue(entity.extraTrackList().isEmpty())
        assertNull(entity.warningMessage)
    }

    @Test
    fun `track tambahan berisi video atau ganda ditolak`() {
        val video = TrackSpec(TrackKind.VIDEO, "https://a.com/v.mp4", false, "mp4")
        val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")
        for (bad in listOf(listOf(video), listOf(sub, sub))) {
            try {
                build(newTask().copy(extraTracks = bad))
                fail("seharusnya melempar")
            } catch (_: IllegalArgumentException) {
            }
        }
    }
}
