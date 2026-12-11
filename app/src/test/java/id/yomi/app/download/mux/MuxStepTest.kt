// app/src/test/java/id/yomi/app/download/mux/MuxStepTest.kt
package id.yomi.app.download.mux

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.ExtraTrackFiles
import id.yomi.app.download.tracks.TrackSpec
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MuxStepTest {
    private lateinit var dir: File
    private lateinit var video: File
    private val audioSpec = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val subSpec = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")

    private class FakeMuxer(var result: MuxResult = MuxResult.Done) : Muxer {
        var request: MuxRequest? = null
        override suspend fun mux(request: MuxRequest): MuxResult {
            this.request = request
            if (result is MuxResult.Done) request.output.writeText("MKV")
            return result
        }
    }

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("muxstep").toFile()
        video = File(dir, "media.part").also { it.writeText("video") }
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun task(vararg specs: TrackSpec) = DownloadTaskEntity(
        id = 7, episodeId = "e", seriesId = "s", seriesTitle = "Judul", episodeLabel = "E1",
        type = DownloadType.HTTP_RANGE, mediaUrl = "https://a.com/v.mp4", status = DownloadStatus.RUNNING,
        queueOrder = 1, seriesFolder = "Judul", fileName = "Judul - E1.ts", tempDir = "tmp/7", outputExtension = "ts",
        extraTracks = ExtraTrackCodec.encode(specs.toList()), createdAtMillis = 0, updatedAtMillis = 0,
    )

    private fun done(spec: TrackSpec, text: String): File =
        ExtraTrackFiles.doneFile(dir, spec.kind).also { it.writeText(text) }

    @Test fun `tanpa file track siap tidak ada yang digabung`() = runBlocking {
        val m = FakeMuxer()
        val r = MuxStep(m).run(task(audioSpec, subSpec), video, dir)
        assertEquals(MuxStepResult.NothingToMux, r)
        assertNull(m.request)
    }

    @Test fun `file track kosong dianggap tidak ada`() = runBlocking {
        done(audioSpec, "")
        val m = FakeMuxer()
        assertEquals(MuxStepResult.NothingToMux, MuxStep(m).run(task(audioSpec), video, dir))
    }

    @Test fun `audio dan subtitle digabung ke mkv bernama sama`() = runBlocking {
        val a = done(audioSpec, "aaa")
        val s = done(subSpec, "1\n00:00:01,000 --> 00:00:02,000\nHai\n")
        val m = FakeMuxer()
        val r = MuxStep(m).run(task(audioSpec, subSpec), video, dir) as MuxStepResult.Muxed
        assertEquals("Judul - E1.mkv", r.fileName)
        assertEquals(File(dir, "muxed.mkv"), r.file)
        assertEquals(setOf(a, s), r.consumed.toSet())
        val req = m.request!!
        assertEquals(video, req.video)
        assertEquals(a, req.audio)
        assertEquals(s, req.subtitle)
        assertEquals("srt", req.subtitleExtension)
        assertEquals(File(dir, "muxed.mkv"), req.output)
    }

    @Test fun `hanya subtitle`() = runBlocking {
        done(subSpec, "1\n00:00:01,000 --> 00:00:02,000\nHai\n")
        val m = FakeMuxer()
        val r = MuxStep(m).run(task(subSpec), video, dir) as MuxStepResult.Muxed
        assertNull(m.request!!.audio)
        assertEquals(1, r.consumed.size)
    }

    @Test fun `ekstensi subtitle dideteksi dari isi bukan dari link`() = runBlocking {
        done(subSpec, "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHai\n")
        val m = FakeMuxer()
        MuxStep(m).run(task(subSpec), video, dir)
        assertEquals("vtt", m.request!!.subtitleExtension)
    }

    @Test fun `gagal menggabung membersihkan hasil dan mengembalikan pesan`() = runBlocking {
        val a = done(audioSpec, "aaa")
        val m = FakeMuxer(MuxResult.Failed("boom"))
        File(dir, "muxed.mkv").writeText("sisa")
        val r = MuxStep(m).run(task(audioSpec), video, dir)
        assertEquals(MuxStepResult.Failed("boom"), r)
        assertFalse(File(dir, "muxed.mkv").exists())
        assertTrue(a.exists())
        assertTrue(video.exists())
    }

    @Test fun `hasil lama dibuang sebelum menggabung`() = runBlocking {
        done(audioSpec, "aaa")
        File(dir, "muxed.mkv").writeText("sisa lama")
        var existedAtCall = true
        val m = object : Muxer {
            override suspend fun mux(request: MuxRequest): MuxResult {
                existedAtCall = request.output.exists()
                request.output.writeText("baru")
                return MuxResult.Done
            }
        }
        MuxStep(m).run(task(audioSpec), video, dir)
        assertFalse(existedAtCall)
    }

    @Test fun `nama mkv mengganti ekstensi terakhir saja`() {
        assertEquals("Judul - E1.mkv", MuxNaming.mkvName("Judul - E1.ts"))
        assertEquals("Judul v1.2 - E1.mkv", MuxNaming.mkvName("Judul v1.2 - E1.mp4"))
        assertEquals("Tanpa ekstensi.mkv", MuxNaming.mkvName("Tanpa ekstensi"))
        assertEquals(".bashrc.mkv", MuxNaming.mkvName(".bashrc"))
    }
}
