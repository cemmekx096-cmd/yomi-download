// app/src/test/java/id/yomi/app/player/SubtitleSidecarsTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleSidecarsTest {

    @Test fun `tipe dari ekstensi`() {
        assertEquals(SubtitleSidecars.MIME_SRT, SubtitleSidecars.mimeOfExtension("srt"))
        assertEquals(SubtitleSidecars.MIME_VTT, SubtitleSidecars.mimeOfExtension(".VTT"))
        assertEquals(SubtitleSidecars.MIME_SSA, SubtitleSidecars.mimeOfExtension("ass"))
        assertEquals(SubtitleSidecars.MIME_SSA, SubtitleSidecars.mimeOfExtension("ssa"))
        assertNull(SubtitleSidecars.mimeOfExtension("mp4"))
        assertNull(SubtitleSidecars.mimeOfExtension(""))
    }

    @Test fun `tipe dari nama atau link`() {
        assertEquals(SubtitleSidecars.MIME_VTT, SubtitleSidecars.mimeOfName("https://a.b/x/sub.vtt?t=1"))
        assertEquals(SubtitleSidecars.MIME_SRT, SubtitleSidecars.mimeOfName("file:///c/kisskh_sub_9.srt"))
        assertEquals(SubtitleSidecars.MIME_SRT, SubtitleSidecars.mimeOfName("https://a.b/sub"))
        assertEquals(SubtitleSidecars.MIME_SRT, SubtitleSidecars.mimeOfName("https://a.b/x.bin"))
    }

    @Test fun `subtitle di samping video ditemukan`() {
        val r = SubtitleSidecars.matches(
            "Drama - E03.ts",
            listOf("Drama - E03.ts", "Drama - E03.srt", "Drama - E04.srt", "Drama - E03.en.srt", "Drama - E03.jpg", "Drama - E03.id.ass"),
        )
        assertEquals(listOf("Drama - E03.srt", "Drama - E03.en.srt", "Drama - E03.id.ass"), r)
    }

    @Test fun `episode berawalan sama tidak tertukar`() {
        val r = SubtitleSidecars.matches("Drama - E1.mp4", listOf("Drama - E10.srt", "Drama - E1.srt"))
        assertEquals(listOf("Drama - E1.srt"), r)
    }

    @Test fun `tanpa subtitle hasil kosong`() {
        assertEquals(emptyList<String>(), SubtitleSidecars.matches("a.mp4", listOf("a.mp4", "b.srt")))
        assertEquals(emptyList<String>(), SubtitleSidecars.matches(".mp4", listOf(".mp4.srt")))
    }

    @Test fun `kode bahasa dari nama`() {
        assertNull(SubtitleSidecars.languageOf("D - E1.mp4", "D - E1.srt"))
        assertEquals("id", SubtitleSidecars.languageOf("D - E1.mp4", "D - E1.id.srt"))
        assertNull(SubtitleSidecars.languageOf("D - E1.mp4", "D - E1.a.b.srt"))
    }
}
