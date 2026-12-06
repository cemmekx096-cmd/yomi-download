// app/src/test/java/id/yomi/app/download/db/DownloadTaskEntityTest.kt
package id.yomi.app.download.db

import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.tracks.ExtraTrackCodec
import id.yomi.app.download.tracks.TrackSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadTaskEntityTest {
    private fun task(pending: String?) = DownloadTaskEntity(
        episodeId = "e", seriesId = "s", seriesTitle = "J", episodeLabel = "E01",
        type = DownloadType.HTTP_RANGE, mediaUrl = "https://a.com/v.mp4", queueOrder = 1,
        seriesFolder = "J", fileName = "J - E01.mp4", outputExtension = "mp4",
        pendingDecision = pending, createdAtMillis = 0, updatedAtMillis = 0,
    )

    @Test fun `tanpa keputusan menunggu`() {
        assertNull(task(null).pendingDecisionKind())
    }

    @Test fun `audio dan subtitle dikenali`() {
        assertEquals(TrackKind.AUDIO, task("AUDIO").pendingDecisionKind())
        assertEquals(TrackKind.SUBTITLE, task("SUBTITLE").pendingDecisionKind())
    }

    @Test fun `isi tidak dikenal dianggap tidak menunggu`() {
        assertNull(task("").pendingDecisionKind())
        assertNull(task("audio").pendingDecisionKind())
        assertNull(task("LAINNYA").pendingDecisionKind())
    }

    @Test fun `nilai awal tanpa peringatan dan tanpa track tambahan`() {
        val t = task(null)
        assertNull(t.warningMessage)
        assertEquals("", t.extraTracks)
    }

    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m4a", false, "m4a")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")
    private fun withTracks(pending: String?) =
        task(pending).copy(extraTracks = ExtraTrackCodec.encode(listOf(audio, sub)), warningMessage = "lama")

    @Test fun `membuang track mengosongkan keputusan dan mencatat peringatan`() {
        val after = withTracks("AUDIO").withoutExtraTrack(TrackKind.AUDIO, "Audio dilewati.", 99L)
        assertEquals(listOf(sub), after.extraTrackList())
        assertNull(after.pendingDecisionKind())
        assertEquals("Audio dilewati.", after.warningMessage)
        assertEquals(99L, after.updatedAtMillis)
    }

    @Test fun `membuang track yang tidak ada hanya mengosongkan keputusan`() {
        val before = task("AUDIO").copy(extraTracks = ExtraTrackCodec.encode(listOf(sub)), warningMessage = "lama")
        val after = before.withoutExtraTrack(TrackKind.AUDIO, "Audio dilewati.", 5L)
        assertEquals(listOf(sub), after.extraTrackList())
        assertNull(after.pendingDecisionKind())
        assertEquals("lama", after.warningMessage)
    }

    @Test fun `membuang track terakhir menghasilkan task biasa`() {
        val one = task(null).copy(extraTracks = ExtraTrackCodec.encode(listOf(sub)))
        assertEquals("", one.withoutExtraTrack(TrackKind.SUBTITLE, "x", 1L).extraTracks)
    }
}
