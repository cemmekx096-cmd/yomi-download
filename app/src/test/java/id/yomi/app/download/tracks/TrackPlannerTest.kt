// app/src/test/java/id/yomi/app/download/tracks/TrackPlannerTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackPlannerTest {

    private fun plans(text: String): List<TrackPlan> {
        val r = TrackPlanner.plan(TaggedLinkParser.parse(text))
        assertTrue("diharapkan Ok: ${(r as? PlanResult.Invalid)?.problems}", r is PlanResult.Ok)
        return (r as PlanResult.Ok).plans
    }

    private fun problems(text: String): List<String> {
        val r = TrackPlanner.plan(TaggedLinkParser.parse(text))
        assertTrue("diharapkan Invalid", r is PlanResult.Invalid)
        return (r as PlanResult.Invalid).problems
    }

    @Test fun `satu id tiga track diurutkan audio subtitle video`() {
        val p = plans("1_s:https://a.b/s.srt\n1_v:https://a.b/v.mp4\n1_a:https://a.b/a.m4a").single()
        assertEquals(listOf(TrackKind.AUDIO, TrackKind.SUBTITLE, TrackKind.VIDEO), p.tracks.map { it.kind })
        assertEquals("https://a.b/v.mp4", p.video.url)
        assertEquals("https://a.b/a.m4a", p.audio!!.url)
        assertEquals("https://a.b/s.srt", p.subtitle!!.url)
    }

    @Test fun `hanya video`() {
        val p = plans("1_v:https://a.b/v.mp4").single()
        assertEquals(1, p.tracks.size)
        assertNull(p.audio)
        assertNull(p.subtitle)
    }

    @Test fun `video dan subtitle tanpa audio`() {
        val p = plans("1_v:https://a.b/v.mp4\n1_s:https://a.b/s.vtt").single()
        assertEquals(listOf(TrackKind.SUBTITLE, TrackKind.VIDEO), p.tracks.map { it.kind })
        assertNull(p.audio)
    }

    @Test fun `beberapa id menjadi beberapa tugas dengan urutan kemunculan`() {
        val ps = plans("b_v:https://a.b/1.mp4\na_v:https://a.b/2.mp4\nb_s:https://a.b/1.srt")
        assertEquals(listOf("b", "a"), ps.map { it.groupId })
        assertEquals(2, ps[0].tracks.size)
        assertEquals(1, ps[1].tracks.size)
    }

    @Test fun `ekstensi video dari link`() {
        assertEquals("mp4", plans("1_v:https://a.b/v.mp4").single().video.extension)
        assertEquals("mkv", plans("1_v:https://a.b/V.MKV?x=1").single().video.extension)
        assertEquals("mp4", plans("1_v:https://a.b/unduh").single().video.extension)
        assertEquals("mp4", plans("1_v:https://a.b/get.php").single().video.extension)
    }

    @Test fun `link m3u8 menjadi hls dengan hasil ts`() {
        val v = plans("1_v:https://a.b/i.m3u8?token=1.mp4").single().video
        assertTrue(v.hls)
        assertEquals("ts", v.extension)
        assertFalse(plans("1_v:https://a.b/v.mp4").single().video.hls)
    }

    @Test fun `ekstensi audio`() {
        assertEquals("m4a", plans("1_v:https://a.b/v.mp4\n1_a:https://a.b/a.m4a").single().audio!!.extension)
        assertEquals("mp3", plans("1_v:https://a.b/v.mp4\n1_a:https://a.b/a.mp3").single().audio!!.extension)
        assertEquals("m4a", plans("1_v:https://a.b/v.mp4\n1_a:https://a.b/audio").single().audio!!.extension) // bawaan
        assertEquals("ts", plans("1_v:https://a.b/v.mp4\n1_a:https://a.b/a.m3u8").single().audio!!.extension)
    }

    @Test fun `ekstensi subtitle`() {
        assertEquals("vtt", plans("1_v:https://a.b/v.mp4\n1_s:https://a.b/s.vtt").single().subtitle!!.extension)
        assertEquals("ass", plans("1_v:https://a.b/v.mp4\n1_s:https://a.b/s.ASS").single().subtitle!!.extension)
        assertEquals("srt", plans("1_v:https://a.b/v.mp4\n1_s:https://a.b/sub?lang=id").single().subtitle!!.extension) // tebakan
        assertEquals("srt", plans("1_v:https://a.b/v.mp4\n1_s:https://a.b/s.php").single().subtitle!!.extension)
    }

    @Test fun `id tanpa video ditolak`() {
        val p = problems("7_a:https://a.b/a.m4a\n7_s:https://a.b/s.srt")
        assertTrue(p.single().contains("'7'"))
        assertTrue(p.single().contains("video"))
    }

    @Test fun `tag ganda dalam satu id ditolak dengan nomor baris`() {
        val p = problems("1_v:https://a.b/1.mp4\n1_v:https://a.b/2.mp4")
        assertEquals(1, p.size)
        assertTrue(p[0].contains("baris 1, 2"))
    }

    @Test fun `audio ganda dan subtitle ganda ditolak`() {
        val p = problems("1_v:https://a.b/v.mp4\n1_a:https://a.b/a1.m4a\n1_a:https://a.b/a2.m4a\n1_s:https://a.b/1.srt\n1_s:https://a.b/2.srt")
        assertEquals(2, p.size)
    }

    @Test fun `satu id salah tidak menggagalkan penjelasan id lain tetapi seluruh hasil Invalid`() {
        val p = problems("a_v:https://a.b/v.mp4\nb_s:https://a.b/s.srt\nc_v:https://a.b/v.mp4\nc_v:https://a.b/w.mp4")
        assertEquals(2, p.size)
    }

    @Test fun `masalah dari pembaca diteruskan`() {
        val p = problems("1_x:https://a.b/v.mp4")
        assertTrue(p.single().contains("Baris 1"))
    }

    @Test fun `teks kosong ditolak dengan petunjuk`() {
        assertTrue(problems("").single().contains("Tidak ada link"))
    }

    @Test fun `id kosong ditulis tanpa id di pesan`() {
        assertTrue(problems("a:https://a.b/a.m4a").single().contains("(tanpa id)"))
    }
}
