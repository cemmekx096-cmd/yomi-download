// app/src/test/java/id/yomi/app/download/storage/FileNameSanitizerTest.kt
package id.yomi.app.download.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FileNameSanitizerTest {

    private fun byteSize(s: String) = s.toByteArray(Charsets.UTF_8).size

    /**
     * Membuat string dari nomor code point Unicode.
     * Dipakai supaya file ini murni ASCII: karakter khusus (spasi non-breaking, lebar nol, kanji,
     * emoji) tidak ditulis langsung di sumber, jadi aman disalin lewat chat tanpa berubah.
     */
    private fun cp(vararg codePoints: Int): String =
        buildString { codePoints.forEach { appendCodePoint(it) } }

    // ------------------------------------------------------------ sanitize: dasar

    @Test
    fun `judul normal tidak berubah`() {
        assertEquals("Love on the Menu (2026)", FileNameSanitizer.sanitize("Love on the Menu (2026)"))
    }

    @Test
    fun `karakter terlarang diganti spasi lalu dirapikan`() {
        assertEquals("Fate Zero Re Start", FileNameSanitizer.sanitize("Fate/Zero: Re*Start?"))
        assertEquals("Re Zero", FileNameSanitizer.sanitize("Re:Zero"))
        assertEquals("a b c d e f g h i j", FileNameSanitizer.sanitize("a\\b/c:d*e?f\"g<h>i|j"))
    }

    @Test
    fun `spasi berlebih tab dan baris baru dirapikan`() {
        assertEquals("Hello World", FileNameSanitizer.sanitize("  Hello \t\n  World  "))
        // dua spasi non-breaking (U+00A0) di antara A dan B
        assertEquals("A B", FileNameSanitizer.sanitize("A" + cp(0x00A0, 0x00A0) + "B"))
    }

    @Test
    fun `karakter kontrol dan lebar nol dibuang`() {
        assertEquals("AB", FileNameSanitizer.sanitize("A" + cp(0x0000) + "B")) // NUL
        assertEquals("AB", FileNameSanitizer.sanitize("A" + cp(0x200B) + "B")) // zero-width space
    }

    @Test
    fun `surrogate tunggal dibuang`() {
        assertEquals("AB", FileNameSanitizer.sanitize("A" + cp(0xD800) + "B"))
    }

    @Test
    fun `unicode dinormalisasi ke NFC`() {
        val decomposed = cp(0x0065, 0x0301) // huruf e + tanda aksen gabung
        val composed = cp(0x00E9) // satu karakter e beraksen
        assertEquals(2, decomposed.length)
        assertEquals(composed, FileNameSanitizer.sanitize(decomposed))
    }

    // ------------------------------------------------------------ sanitize: titik dan kosong

    @Test
    fun `titik di awal dan akhir dibuang`() {
        assertEquals("hidden", FileNameSanitizer.sanitize(".hidden"))
        assertEquals("Title", FileNameSanitizer.sanitize("Title..."))
        assertEquals("Title", FileNameSanitizer.sanitize("Title . "))
    }

    @Test
    fun `hanya titik atau kosong memakai fallback`() {
        assertEquals("Untitled", FileNameSanitizer.sanitize(""))
        assertEquals("Untitled", FileNameSanitizer.sanitize("   "))
        assertEquals("Untitled", FileNameSanitizer.sanitize("..."))
        assertEquals("Untitled", FileNameSanitizer.sanitize("..", fallback = "///"))
        assertEquals("Tanpa Judul", FileNameSanitizer.sanitize("", fallback = "Tanpa Judul"))
    }

    // ------------------------------------------------------------ sanitize: nama dicadangkan

    @Test
    fun `nama dicadangkan Windows diberi awalan`() {
        assertEquals("_CON", FileNameSanitizer.sanitize("CON"))
        assertEquals("_con.txt", FileNameSanitizer.sanitize("con.txt"))
        assertEquals("_COM1", FileNameSanitizer.sanitize("COM1"))
        assertEquals("_NUL", FileNameSanitizer.sanitize("NUL "))
        assertEquals("Console", FileNameSanitizer.sanitize("Console"))
        assertEquals("COM10", FileNameSanitizer.sanitize("COM10"))
    }

    // ------------------------------------------------------------ sanitize: batas byte

    @Test
    fun `batas panjang dihitung dalam byte`() {
        val ascii = FileNameSanitizer.sanitize("a".repeat(300))
        assertEquals(FileNameSanitizer.DEFAULT_MAX_BYTES, byteSize(ascii))

        val hiragana = cp(0x3042) // satu huruf Jepang = 3 byte di UTF-8
        val jp = FileNameSanitizer.sanitize(hiragana.repeat(100))
        assertEquals(40, jp.length)
        assertEquals(120, byteSize(jp))
    }

    @Test
    fun `pemotongan tidak membelah karakter`() {
        val hiragana = cp(0x3042) // 3 byte
        assertEquals(hiragana.repeat(3), FileNameSanitizer.sanitize(hiragana.repeat(10), maxBytes = 10))

        val smiley = cp(0x1F600) // emoji = 4 byte, 2 unit char
        val emoji = FileNameSanitizer.sanitize(smiley.repeat(5), maxBytes = 10)
        assertEquals(smiley.repeat(2), emoji)
        assertTrue(byteSize(emoji) <= 10)
    }

    @Test
    fun `spasi di ujung hasil potongan dibuang`() {
        assertEquals("abcde", FileNameSanitizer.sanitize("abcde fghij", maxBytes = 6))
    }

    @Test
    fun `maxBytes tidak valid ditolak`() {
        try {
            FileNameSanitizer.sanitize("a", maxBytes = 0)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    // ------------------------------------------------------------ ekstensi

    @Test
    fun `ekstensi dibersihkan`() {
        assertEquals("mp4", FileNameSanitizer.sanitizeExtension(".MP4"))
        assertEquals("m3u8", FileNameSanitizer.sanitizeExtension("m3u8"))
        assertEquals("targz", FileNameSanitizer.sanitizeExtension("tar.gz"))
        assertEquals("", FileNameSanitizer.sanitizeExtension(""))
        assertEquals("verylong", FileNameSanitizer.sanitizeExtension("verylongextension"))
    }

    // ------------------------------------------------------------ nama kembar

    @Test
    fun `tanpa bentrok nama dipakai apa adanya`() {
        assertEquals("Ep 01.mkv", FileNameSanitizer.uniqueFileName("Ep 01", "mkv", emptyList()))
    }

    @Test
    fun `bentrok diberi sufiks berurutan`() {
        assertEquals("Ep 01 (1).mkv", FileNameSanitizer.uniqueFileName("Ep 01", "mkv", listOf("Ep 01.mkv")))
        assertEquals(
            "Ep 01 (2).mkv",
            FileNameSanitizer.uniqueFileName("Ep 01", "mkv", listOf("Ep 01.mkv", "Ep 01 (1).mkv")),
        )
    }

    @Test
    fun `perbandingan nama kembar tidak peka huruf besar kecil`() {
        assertEquals("Ep 01 (1).mkv", FileNameSanitizer.uniqueFileName("Ep 01", "mkv", listOf("ep 01.MKV")))
    }

    @Test
    fun `versi predikat dan ekstensi kosong atau kotor`() {
        val taken = setOf("Ep 01")
        assertEquals("Ep 01 (1)", FileNameSanitizer.uniqueFileName("Ep 01", "") { it in taken })
        assertEquals("Ep 02.mkv", FileNameSanitizer.uniqueFileName("Ep 02", ".MKV") { false })
    }

    @Test
    fun `terlalu banyak bentrok melempar error`() {
        try {
            FileNameSanitizer.uniqueFileName("Ep 01", "mkv") { true }
            fail("seharusnya melempar IllegalStateException")
        } catch (_: IllegalStateException) {
        }
    }
}
