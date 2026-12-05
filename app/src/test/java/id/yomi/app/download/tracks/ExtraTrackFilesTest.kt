// app/src/test/java/id/yomi/app/download/tracks/ExtraTrackFilesTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test

class ExtraTrackFilesTest {
    private val dir = File("/tmp/x/42")

    @Test
    fun `nama file sementara per jenis berbeda`() {
        assertEquals(File(dir, "extra_audio.part"), ExtraTrackFiles.partFile(dir, TrackKind.AUDIO))
        assertEquals(File(dir, "extra_subtitle.part"), ExtraTrackFiles.partFile(dir, TrackKind.SUBTITLE))
        assertEquals(File(dir, "extra_audio.done"), ExtraTrackFiles.doneFile(dir, TrackKind.AUDIO))
        assertEquals(File(dir, "extra_subtitle.done"), ExtraTrackFiles.doneFile(dir, TrackKind.SUBTITLE))
    }

    @Test
    fun `part dan done tidak pernah sama`() {
        for (k in listOf(TrackKind.AUDIO, TrackKind.SUBTITLE)) {
            assertNotEquals(ExtraTrackFiles.partFile(dir, k), ExtraTrackFiles.doneFile(dir, k))
        }
    }

    @Test
    fun `video ditolak`() {
        for (call in listOf<() -> Any>(
            { ExtraTrackFiles.partFile(dir, TrackKind.VIDEO) },
            { ExtraTrackFiles.doneFile(dir, TrackKind.VIDEO) },
            { ExtraTrackFiles.sidecarName("a.mp4", TrackKind.VIDEO, "mp4") },
        )) {
            try {
                call()
                fail("seharusnya melempar")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun `subtitle mengikuti nama video tanpa penanda`() {
        assertEquals("Judul - E01.srt", ExtraTrackFiles.sidecarName("Judul - E01.mp4", TrackKind.SUBTITLE, "srt"))
        assertEquals("Judul - E01.vtt", ExtraTrackFiles.sidecarName("Judul - E01.mkv", TrackKind.SUBTITLE, "vtt"))
    }

    @Test
    fun `audio diberi penanda audio`() {
        assertEquals("Judul - E01.audio.m4a", ExtraTrackFiles.sidecarName("Judul - E01.mp4", TrackKind.AUDIO, "m4a"))
        assertEquals("Judul - E01.audio.ts", ExtraTrackFiles.sidecarName("Judul - E01.ts", TrackKind.AUDIO, "ts"))
    }

    @Test
    fun `nama pendamping audio tidak bentrok dengan video ber ekstensi sama`() {
        val video = "Judul - E01.ts"
        assertNotEquals(video, ExtraTrackFiles.sidecarName(video, TrackKind.AUDIO, "ts"))
    }
}
