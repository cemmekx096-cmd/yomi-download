// app/src/test/java/id/yomi/app/download/tracks/TaggedLinkParserTest.kt
package id.yomi.app.download.tracks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaggedLinkParserTest {

    private fun parse(text: String) = TaggedLinkParser.parse(text)

    @Test fun `tiga link satu id`() {
        val r = parse(
            """
            08539_v:https://cdn.site/v.m3u8
            08539_a:https://cdn.site/a.m4a
            08539_s:https://cdn.site/s.srt
            """.trimIndent(),
        )
        assertTrue(r.ok)
        assertEquals(3, r.links.size)
        assertEquals(listOf(TrackTag.VIDEO, TrackTag.AUDIO, TrackTag.SUBTITLE), r.links.map { it.tag })
        assertEquals(listOf("08539", "08539", "08539"), r.links.map { it.id })
        assertEquals("https://cdn.site/v.m3u8", r.links[0].url)
        assertEquals(listOf(1, 2, 3), r.links.map { it.line })
    }

    @Test fun `contoh dari pemilik proyek`() {
        val r = parse("08539_v:https://a.b/x.mp4\nBtth_v:https://a.b/y.mp4")
        assertTrue(r.ok)
        assertEquals(listOf("08539", "Btth"), r.links.map { it.id })
    }

    @Test fun `link boleh mengandung titik dua dan garis bawah`() {
        val r = parse("x_v:https://cdn.site:8080/a_b_v:c/v_1.mp4?t=1:2")
        assertTrue(r.problems.toString(), r.ok)
        assertEquals("x", r.links[0].id)
        assertEquals("https://cdn.site:8080/a_b_v:c/v_1.mp4?t=1:2", r.links[0].url)
    }

    @Test fun `id boleh mengandung garis bawah dan spasi`() {
        val r = parse("Judul Anime_ep_01_s:https://a.b/s.srt")
        assertTrue(r.ok)
        assertEquals("Judul Anime_ep_01", r.links[0].id)
        assertEquals(TrackTag.SUBTITLE, r.links[0].tag)
    }

    @Test fun `tag tidak peka huruf besar kecil`() {
        val r = parse("a_V:https://a.b/v.mp4\na_A:https://a.b/a.m4a\na_S:https://a.b/s.srt")
        assertEquals(listOf(TrackTag.VIDEO, TrackTag.AUDIO, TrackTag.SUBTITLE), r.links.map { it.tag })
    }

    @Test fun `baris hanya tag tanpa id`() {
        val r = parse("v:https://a.b/v.mp4\n_a:https://a.b/a.m4a")
        assertTrue(r.ok)
        assertEquals(listOf("", ""), r.links.map { it.id })
    }

    @Test fun `baris kosong dan komentar dilewati`() {
        val r = parse("\n  \n# komentar\n1_v:https://a.b/v.mp4\n\n")
        assertTrue(r.ok)
        assertEquals(1, r.links.size)
        assertEquals(4, r.links[0].line)
    }

    @Test fun `spasi di sekitar dibuang`() {
        val r = parse("  1_v :  https://a.b/v.mp4  ")
        assertTrue(r.ok)
        assertEquals("https://a.b/v.mp4", r.links[0].url)
    }

    @Test fun `link tanpa skema dilengkapi`() {
        val r = parse("1_v:cdn.site/v.mp4")
        assertTrue(r.problems.toString(), r.ok)
        assertEquals("https://cdn.site/v.mp4", r.links[0].url)
    }

    @Test fun `tag tidak dikenal dilaporkan dengan nomor baris`() {
        val r = parse("1_v:https://a.b/v.mp4\n1_x:https://a.b/x")
        assertFalse(r.ok)
        assertEquals(1, r.links.size) // baris benar tetap terbaca
        assertTrue(r.problems.single().contains("Baris 2"))
        assertTrue(r.problems.single().contains("'x'"))
    }

    @Test fun `tag lebih dari satu huruf ditolak`() {
        assertTrue(parse("1_video:https://a.b/v.mp4").problems.single().contains("'video'"))
    }

    @Test fun `baris tanpa titik dua`() {
        assertTrue(parse("1_v https://a.b/v.mp4").problems.single().contains("Baris 1"))
    }

    @Test fun `link kosong atau tidak valid`() {
        assertTrue(parse("1_v:").problems.single().contains("Baris 1"))
        assertTrue(parse("1_v:tidak valid dengan spasi").problems.single().contains("link"))
        assertTrue(parse("1_v:ftp://a.b/x").problems.single().contains("link"))
    }

    @Test fun `semua masalah dilaporkan sekaligus`() {
        val r = parse("a\nb_q:https://x.y/z\n1_v:")
        assertEquals(3, r.problems.size)
    }

    @Test fun `teks kosong tidak ada link dan tidak ada masalah`() {
        val r = parse("")
        assertTrue(r.ok)
        assertTrue(r.links.isEmpty())
    }

    @Test fun `looksTagged mengenali format bertanda`() {
        assertTrue(TaggedLinkParser.looksTagged("08539_v:https://a.b/v.mp4"))
        assertTrue(TaggedLinkParser.looksTagged("# catatan\nv:https://a.b/v.mp4"))
        assertTrue(TaggedLinkParser.looksTagged("ep1.5_s:https://a.b/s.srt"))
    }

    @Test fun `looksTagged menolak link biasa`() {
        assertFalse(TaggedLinkParser.looksTagged("https://a.b/v.mp4"))
        assertFalse(TaggedLinkParser.looksTagged("cdn.site:8080/v.mp4"))
        assertFalse(TaggedLinkParser.looksTagged(""))
        assertFalse(TaggedLinkParser.looksTagged("http://a.b/x_v:y"))
    }
}
