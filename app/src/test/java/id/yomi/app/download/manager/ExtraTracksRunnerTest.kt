// app/src/test/java/id/yomi/app/download/manager/ExtraTracksRunnerTest.kt
package id.yomi.app.download.manager

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import id.yomi.app.download.testutil.InMemoryTaskStore
import id.yomi.app.download.tracks.ExtraFetcher
import id.yomi.app.download.tracks.ExtraResult
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.ExtraTrackFiles
import id.yomi.app.download.tracks.MultiTrackProgress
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

class ExtraTracksRunnerTest {
    private lateinit var dir: File
    private lateinit var store: InMemoryTaskStore
    private val live = LiveProgress()
    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")
    private val srtText = "1\n00:00:01,000 --> 00:00:02,000\nHai\n"

    private val calls = ArrayList<TrackKind>()
    private val phases = ArrayList<String?>()
    private var script: (TrackSpec, File) -> ExtraResult = { spec, target ->
        target.writeText(if (spec.kind == TrackKind.SUBTITLE) srtText else "AUDIODATA")
        ExtraResult.Completed(target.length())
    }

    @Before fun setUp() {
        dir = java.nio.file.Files.createTempDirectory("runner").toFile()
        store = InMemoryTaskStore()
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun runner() = ExtraTracksRunner(
        store,
        ExtraFetcher { spec, _, target, progress ->
            calls += spec.kind
            phases += live.snapshot(1)?.phase
            progress.onProgress(3, 10)
            script(spec, target)
        },
        live,
    )

    private fun newTask(vararg specs: TrackSpec, pending: String? = null): Long {
        val id = store.add(status = DownloadStatus.RUNNING, extraTracks = ExtraTrackCodec.encode(specs.toList()))
        assertEquals(1L, id)
        if (pending != null) runBlocking { store.setPendingDecision(id, TrackKind.valueOf(pending)) }
        return id
    }

    private fun tracker(vararg specs: TrackSpec) = MultiTrackProgress(specs.map { it.kind } + TrackKind.VIDEO)

    private fun runIt(vararg specs: TrackSpec, pending: String? = null): Boolean = runBlocking {
        val id = newTask(*specs, pending = pending)
        runner().run(store.get(id)!!, dir, tracker(*specs))
    }

    @Test fun `audio dan subtitle diunduh berurutan lalu video boleh mulai`() {
        assertTrue(runIt(audio, sub))
        assertEquals(listOf(TrackKind.AUDIO, TrackKind.SUBTITLE), calls)
        assertTrue(ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).isFile)
        assertTrue(ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).isFile)
        assertFalse(ExtraTrackFiles.partFile(dir, TrackKind.AUDIO).exists())
        assertEquals(DownloadStatus.RUNNING, store.statusOf(1))
        assertEquals("Video", live.snapshot(1)!!.phase)
    }

    @Test fun `fase mengikuti track yang sedang diunduh`() {
        runIt(audio, sub)
        assertEquals(listOf("Audio", "Subtitle"), phases)
    }

    @Test fun `progres track tambahan dilaporkan ke progres hidup`() {
        runIt(audio)
        val snap = live.snapshot(1)!!
        assertTrue(snap.bytesDone > 0)
    }

    @Test fun `track yang sudah selesai dilewati saat dilanjutkan`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).writeText("LAMA")
        assertTrue(runIt(audio, sub))
        assertEquals(listOf(TrackKind.SUBTITLE), calls)
        assertEquals("LAMA", ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).readText())
    }

    @Test fun `file selesai yang kosong tidak dianggap selesai`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).writeText("")
        runIt(audio)
        assertEquals(listOf(TrackKind.AUDIO), calls)
    }

    @Test fun `audio mati menjeda tugas dengan pertanyaan dan menandai keputusan`() {
        script = { _, _ -> ExtraResult.Failed(DownloadError(ErrorKind.NOT_FOUND, "x", 404)) }
        assertFalse(runIt(audio, sub))
        assertEquals(DownloadStatus.PAUSED, store.statusOf(1))
        assertEquals(TrackKind.AUDIO, store.pendingOf(1))
        assertEquals("Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?", store.errorOf(1))
        assertEquals(listOf(TrackKind.AUDIO), calls) // subtitle belum dicoba
    }

    @Test fun `subtitle mati menjeda dan audio yang sudah selesai dipertahankan`() {
        script = { spec, target ->
            if (spec.kind == TrackKind.AUDIO) {
                target.writeText("AUDIODATA")
                ExtraResult.Completed(target.length())
            } else {
                ExtraResult.Failed(DownloadError(ErrorKind.NETWORK, "putus"))
            }
        }
        assertFalse(runIt(audio, sub))
        assertEquals(TrackKind.SUBTITLE, store.pendingOf(1))
        assertTrue(store.errorOf(1)!!.startsWith("Subtitle gagal diunduh"))
        assertTrue(ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).isFile)
    }

    @Test fun `sisa file sebagian dibuang saat gagal`() {
        script = { _, target ->
            target.writeText("separuh")
            ExtraResult.Failed(DownloadError(ErrorKind.TIMEOUT, "lama"))
        }
        runIt(audio)
        assertFalse(ExtraTrackFiles.partFile(dir, TrackKind.AUDIO).exists())
    }

    @Test fun `ruang habis menjeda tanpa bertanya`() {
        script = { _, _ -> ExtraResult.Failed(DownloadError(ErrorKind.DISK_FULL, "penuh")) }
        assertFalse(runIt(audio))
        assertEquals(DownloadStatus.PAUSED, store.statusOf(1))
        assertNull(store.pendingOf(1))
        assertEquals("penuh", store.errorOf(1))
    }

    @Test fun `hasil jeda dari pengunduh menjeda tugas dengan alasannya`() {
        script = { _, _ -> ExtraResult.Paused("Ruang penyimpanan habis") }
        assertFalse(runIt(audio))
        assertEquals(DownloadStatus.PAUSED, store.statusOf(1))
        assertNull(store.pendingOf(1))
        assertEquals("Ruang penyimpanan habis", store.errorOf(1))
    }

    @Test fun `pembatalan jaringan menggagalkan tugas`() {
        script = { _, _ -> ExtraResult.Failed(DownloadError(ErrorKind.CANCELLED, "batal")) }
        assertFalse(runIt(audio))
        assertEquals(DownloadStatus.FAILED, store.statusOf(1))
        assertEquals("Gagal mengunduh audio: batal", store.errorOf(1))
    }

    @Test fun `subtitle berupa halaman web dianggap gagal`() {
        script = { _, target ->
            target.writeText("<!DOCTYPE html><html><body>404</body></html>")
            ExtraResult.Completed(target.length())
        }
        assertFalse(runIt(sub))
        assertEquals(TrackKind.SUBTITLE, store.pendingOf(1))
        assertTrue(store.errorOf(1)!!.contains("bukan subtitle"))
        assertFalse(ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).exists())
    }

    @Test fun `file kosong dianggap gagal`() {
        script = { _, target ->
            target.writeText("")
            ExtraResult.Completed(0)
        }
        assertFalse(runIt(audio))
        assertEquals(TrackKind.AUDIO, store.pendingOf(1))
        assertTrue(store.errorOf(1)!!.contains("kosong"))
    }

    @Test fun `keputusan lama dihapus saat tugas dijalankan lagi`() {
        assertTrue(runIt(audio, pending = "AUDIO"))
        assertNull(store.pendingOf(1))
    }

    // ------------------------------------------------------------ memindahkan file pendamping

    private fun finishWith(video: String = "Judul - E1.mp4", vararg specs: TrackSpec): Pair<List<String>, File> {
        val task = runBlocking { store.get(newTask(*specs))!! }
        val outDir = File(dir, "download/Judul").also { it.mkdirs() }
        val finalFile = File(outDir, video).also { it.writeText("VIDEO") }
        val problems = runner().finish(task, dir, finalFile)
        return problems to outDir
    }

    @Test fun `file pendamping dipindah ke sebelah video`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).writeText("AUDIODATA")
        ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).writeText(srtText)
        val (problems, out) = finishWith(specs = arrayOf(audio, sub))
        assertTrue(problems.isEmpty())
        assertEquals(setOf("Judul - E1.mp4", "Judul - E1.audio.m4a", "Judul - E1.srt"), out.list()!!.toSet())
        assertEquals("AUDIODATA", File(out, "Judul - E1.audio.m4a").readText())
        assertFalse(ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO).exists())
    }

    @Test fun `ekstensi subtitle mengikuti isi file bukan tebakan`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).writeText("WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHai")
        val (_, out) = finishWith(specs = arrayOf(sub)) // spec berekstensi srt
        assertTrue(out.list()!!.toList().contains("Judul - E1.vtt"))
    }

    @Test fun `ekstensi spec dipakai bila isi subtitle tidak dikenali`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).writeText("aneh")
        val (_, out) = finishWith(specs = arrayOf(sub))
        assertTrue(out.list()!!.toList().contains("Judul - E1.srt"))
    }

    @Test fun `nama bentrok diberi nomor dan file lama tidak tertimpa`() {
        ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE).writeText(srtText)
        val outDir = File(dir, "download/Judul").also { it.mkdirs() }
        File(outDir, "Judul - E1.srt").writeText("PUNYA PENGGUNA")
        val task = runBlocking { store.get(newTask(sub))!! }
        val finalFile = File(outDir, "Judul - E1.mp4").also { it.writeText("VIDEO") }
        runner().finish(task, dir, finalFile)
        assertEquals("PUNYA PENGGUNA", File(outDir, "Judul - E1.srt").readText())
        assertEquals(3, outDir.list()!!.size)
    }

    @Test fun `track tanpa file selesai dilewati tanpa masalah`() {
        val (problems, out) = finishWith(specs = arrayOf(audio, sub))
        assertTrue(problems.isEmpty())
        assertEquals(listOf("Judul - E1.mp4"), out.list()!!.toList())
    }
}
