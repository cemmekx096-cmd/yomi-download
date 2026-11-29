// app/src/test/java/id/yomi/app/download/db/CodecsTest.kt
package id.yomi.app.download.db

import id.yomi.app.download.model.DownloadStatus
import id.yomi.app.download.model.DownloadType
import id.yomi.app.download.model.PartStatus
import id.yomi.app.download.model.TrackKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CodecsTest {

    /** Membuat string dari nomor code point Unicode, supaya file ini murni ASCII. */
    private fun cp(vararg codePoints: Int): String =
        buildString { codePoints.forEach { appendCodePoint(it) } }

    private fun roundTrip(headers: Map<String, String>) =
        HeaderCodec.decode(HeaderCodec.encode(headers))

    // ------------------------------------------------------------ HeaderCodec

    @Test
    fun `header kosong menjadi string kosong dan kembali kosong`() {
        assertEquals("", HeaderCodec.encode(emptyMap()))
        assertEquals(emptyMap<String, String>(), HeaderCodec.decode(""))
        assertEquals(emptyMap<String, String>(), HeaderCodec.decode(null))
    }

    @Test
    fun `header biasa bolak balik sama dan urutan dipertahankan`() {
        val headers = linkedMapOf(
            "Referer" to "https://example.com/watch?id=1",
            "User-Agent" to "Mozilla/5.0 (Linux; Android 14)",
            "Accept" to "*/*",
        )
        val result = roundTrip(headers)
        assertEquals(headers, result)
        assertEquals(headers.keys.toList(), result.keys.toList())
    }

    @Test
    fun `karakter pemisah dan persen di nilai tidak merusak`() {
        val headers = mapOf(
            "Cookie" to "a=1; b=2&c=3",
            "X-Token" to "100%+ok=yes",
            "X-Plus" to "a+b c",
            "X-Comma" to "x,y",
        )
        assertEquals(headers, roundTrip(headers))
    }

    @Test
    fun `nilai kosong dan Unicode bolak balik sama`() {
        val headers = mapOf("X-Empty" to "", "X-Title" to cp(0x3053, 0x3093, 0x306B, 0x3061, 0x306F, 0x1F600))
        assertEquals(headers, roundTrip(headers))
    }

    @Test
    fun `hasil encode tidak mengandung karakter pemisah mentah di dalam nilai`() {
        val encoded = HeaderCodec.encode(mapOf("k" to "a&b=c"))
        assertEquals(1, encoded.count { it == '=' })
        assertEquals(0, encoded.count { it == '&' })
    }

    @Test
    fun `pasangan rusak dilewati tanpa melempar galat`() {
        val decoded = HeaderCodec.decode("good=1&bad=%zz&=novalue&nokey&also=2")
        assertEquals(mapOf("good" to "1", "also" to "2"), decoded)
    }

    // ------------------------------------------------------------ StringListCodec

    @Test
    fun `daftar kosong dan null`() {
        assertEquals("", StringListCodec.encode(emptyList()))
        assertEquals(emptyList<String>(), StringListCodec.decode(""))
        assertEquals(emptyList<String>(), StringListCodec.decode(null))
    }

    @Test
    fun `daftar bolak balik sama termasuk item berisi koma`() {
        val items = listOf("audio-ja", "audio,en", "sub id%1", cp(0x65E5, 0x672C))
        assertEquals(items, StringListCodec.decode(StringListCodec.encode(items)))
    }

    @Test
    fun `item kosong dibuang`() {
        assertEquals("a,b", StringListCodec.encode(listOf("a", "", "b")))
        assertEquals("", StringListCodec.encode(listOf("")))
        assertEquals(listOf("a", "b"), StringListCodec.decode("a,,b"))
    }

    @Test
    fun `item rusak dilewati`() {
        assertEquals(listOf("ok", "fine"), StringListCodec.decode("ok,%zz,fine"))
    }

    // ------------------------------------------------------------ EnumCodec

    @Test
    fun `semua nama enum dikenali bolak balik`() {
        DownloadStatus.values().forEach { assertEquals(it, EnumCodec.status(it.name)) }
        PartStatus.values().forEach { assertEquals(it, EnumCodec.partStatus(it.name)) }
        TrackKind.values().forEach { assertEquals(it, EnumCodec.trackKind(it.name)) }
        DownloadType.values().forEach { assertEquals(it, EnumCodec.downloadType(it.name)) }
    }

    @Test
    fun `status task tidak dikenal menjadi FAILED`() {
        assertEquals(DownloadStatus.FAILED, EnumCodec.status("SEDANG_BERJALAN"))
        assertEquals(DownloadStatus.FAILED, EnumCodec.status(""))
    }

    @Test
    fun `status bagian tidak dikenal menjadi PENDING`() {
        assertEquals(PartStatus.PENDING, EnumCodec.partStatus("LAIN"))
        assertEquals(PartStatus.PENDING, EnumCodec.partStatus(""))
    }

    @Test
    fun `jenis track dan tipe unduhan tidak dikenal melempar galat yang jelas`() {
        try {
            EnumCodec.trackKind("VIDEO_3D")
            fail("seharusnya melempar IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("VIDEO_3D"))
        }
        try {
            EnumCodec.downloadType("TORRENT")
            fail("seharusnya melempar IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("TORRENT"))
        }
    }

    @Test
    fun `nama enum peka huruf besar kecil`() {
        assertEquals(DownloadStatus.FAILED, EnumCodec.status("queued"))
    }
}
