// app/src/test/java/id/yomi/app/download/tracks/ExtraTrackCodecTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ExtraTrackCodecTest {
    private val audio = TrackSpec(TrackKind.AUDIO, "https://a.com/a.m3u8?x=1&y=2|z", true, "ts")
    private val sub = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s.srt", false, "srt")

    @Test
    fun `daftar kosong dikodekan jadi string kosong dan sebaliknya`() {
        assertEquals("", ExtraTrackCodec.encode(emptyList()))
        assertTrue(ExtraTrackCodec.decode("").isEmpty())
        assertTrue(ExtraTrackCodec.decode(null).isEmpty())
    }

    @Test
    fun `audio dan subtitle bisa dibaca kembali berurutan`() {
        val back = ExtraTrackCodec.decode(ExtraTrackCodec.encode(listOf(audio, sub)))
        assertEquals(listOf(audio, sub), back)
    }

    @Test
    fun `link dengan simbol dan pemisah lain tidak rusak`() {
        val odd = TrackSpec(TrackKind.SUBTITLE, "https://a.com/s?a=b&c=d#frag|x:y", false, "vtt")
        assertEquals(listOf(odd), ExtraTrackCodec.decode(ExtraTrackCodec.encode(listOf(odd))))
    }

    @Test
    fun `mode hls dan file dibedakan`() {
        val back = ExtraTrackCodec.decode(ExtraTrackCodec.encode(listOf(audio, sub)))
        assertTrue(back[0].hls)
        assertEquals(false, back[1].hls)
    }

    @Test
    fun `video ditolak saat menyimpan`() {
        try {
            ExtraTrackCodec.encode(listOf(TrackSpec(TrackKind.VIDEO, "https://a.com/v.mp4", false, "mp4")))
            fail("seharusnya melempar")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("video"))
        }
    }

    @Test
    fun `link berisi tab atau baris baru ditolak`() {
        for (bad in listOf("https://a.com/\tx", "https://a.com/\nx", "https://a.com/\rx")) {
            try {
                ExtraTrackCodec.encode(listOf(TrackSpec(TrackKind.AUDIO, bad, false, "m4a")))
                fail("seharusnya melempar untuk $bad")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun `baris rusak dilewati tanpa melempar`() {
        val text = listOf(
            "A\tf\tm4a\thttps://a.com/a.m4a",
            "rusak",
            "V\tf\tmp4\thttps://a.com/v.mp4",
            "S\tx\tsrt\thttps://a.com/s.srt",
            "S\tf\tsrt\t",
            "S\tf\tsrt\thttps://a.com/s.srt",
        ).joinToString("\n")
        val back = ExtraTrackCodec.decode(text)
        assertEquals(2, back.size)
        assertEquals(TrackKind.AUDIO, back[0].kind)
        assertEquals(TrackKind.SUBTITLE, back[1].kind)
    }

    @Test
    fun `without membuang hanya jenis yang diminta`() {
        val text = ExtraTrackCodec.encode(listOf(audio, sub))
        assertEquals(listOf(sub), ExtraTrackCodec.decode(ExtraTrackCodec.without(text, TrackKind.AUDIO)))
        assertEquals(listOf(audio), ExtraTrackCodec.decode(ExtraTrackCodec.without(text, TrackKind.SUBTITLE)))
    }

    @Test
    fun `without pada jenis yang tidak ada tidak mengubah apa pun`() {
        val text = ExtraTrackCodec.encode(listOf(sub))
        assertEquals(text, ExtraTrackCodec.without(text, TrackKind.AUDIO))
        assertEquals("", ExtraTrackCodec.without("", TrackKind.AUDIO))
        assertEquals("", ExtraTrackCodec.without(null, TrackKind.SUBTITLE))
    }

    @Test
    fun `without semua jenis menghasilkan kosong`() {
        val text = ExtraTrackCodec.encode(listOf(audio, sub))
        val none = ExtraTrackCodec.without(ExtraTrackCodec.without(text, TrackKind.AUDIO), TrackKind.SUBTITLE)
        assertEquals("", none)
    }
}
