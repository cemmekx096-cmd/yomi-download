// app/src/test/java/id/yomi/app/download/storage/StoragePathsTest.kt
package id.yomi.app.download.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StoragePathsTest {

    private fun byteSize(s: String) = s.toByteArray(Charsets.UTF_8).size

    /** Membuat string dari nomor code point Unicode, supaya file ini murni ASCII. */
    private fun cp(vararg codePoints: Int): String =
        buildString { codePoints.forEach { appendCodePoint(it) } }

    // ------------------------------------------------------------ episodeLabel

    @Test
    fun `nomor bulat diberi nol di depan sampai dua digit`() {
        assertEquals("E01", StoragePaths.episodeLabel(1f, null))
        assertEquals("E12", StoragePaths.episodeLabel(12f, null))
        assertEquals("E00", StoragePaths.episodeLabel(0f, null))
    }

    @Test
    fun `nomor tiga digit tidak dipotong`() {
        assertEquals("E100", StoragePaths.episodeLabel(100f, null))
        assertEquals("E999", StoragePaths.episodeLabel(999f, null))
    }

    @Test
    fun `nomor pecahan dipertahankan`() {
        assertEquals("E05.5", StoragePaths.episodeLabel(5.5f, null))
        assertEquals("E12.25", StoragePaths.episodeLabel(12.25f, null))
    }

    @Test
    fun `nomor valid mengalahkan judul episode`() {
        assertEquals("E03", StoragePaths.episodeLabel(3f, "Judul Apa Saja"))
    }

    @Test
    fun `nomor tidak valid memakai judul episode yang dibersihkan`() {
        assertEquals("Special OVA", StoragePaths.episodeLabel(null, "Special: OVA"))
        assertEquals("Special OVA", StoragePaths.episodeLabel(-1f, "Special/OVA"))
        assertEquals("Episode", StoragePaths.episodeLabel(Float.NaN, null))
        assertEquals("Episode", StoragePaths.episodeLabel(Float.POSITIVE_INFINITY, "   "))
        assertEquals("Episode", StoragePaths.episodeLabel(10_000f, null))
    }

    // ------------------------------------------------------------ nama

    @Test
    fun `nama folder judul dibersihkan`() {
        assertEquals("Fate Zero", StoragePaths.seriesFolderName("Fate/Zero"))
    }

    @Test
    fun `nama dasar berbentuk judul strip nomor`() {
        assertEquals(
            "Love on the Menu (2026) - E03",
            StoragePaths.baseName("Love on the Menu (2026)", 3f, null),
        )
    }

    // ------------------------------------------------------------ planPaths

    @Test
    fun `rencana path untuk task biasa`() {
        val plan = StoragePaths.planPaths("Love on the Menu", 1f, null, "mkv", emptyList(), 42L)
        assertEquals("Love on the Menu", plan.seriesFolder)
        assertEquals("Love on the Menu - E01.mkv", plan.fileName)
        assertEquals("tmp/42", plan.tempDir)
    }

    @Test
    fun `nama yang sudah ada diberi sufiks tanpa peka huruf besar kecil`() {
        val plan = StoragePaths.planPaths(
            "Love on the Menu", 1f, null, "mkv",
            listOf("love on the menu - e01.MKV"), 1L,
        )
        assertEquals("Love on the Menu - E01 (1).mkv", plan.fileName)
    }

    @Test
    fun `dua task berurutan untuk episode sama mendapat nama berbeda`() {
        val reserved = mutableListOf<String>()
        val names = (1L..3L).map { id ->
            val plan = StoragePaths.planPaths("Show", 1f, null, "mp4", reserved, id)
            reserved += plan.fileName
            plan.fileName
        }
        assertEquals(listOf("Show - E01.mp4", "Show - E01 (1).mp4", "Show - E01 (2).mp4"), names)
    }

    @Test
    fun `folder sementara berbeda untuk tiap task`() {
        val a = StoragePaths.planPaths("Show", 1f, null, "mp4", emptyList(), 1L)
        val b = StoragePaths.planPaths("Show", 2f, null, "mp4", emptyList(), 2L)
        assertNotEquals(a.tempDir, b.tempDir)
    }

    @Test
    fun `judul panjang berhuruf Jepang tetap di bawah 255 byte`() {
        val title = cp(0x3042).repeat(200) // 3 byte per huruf
        val first = StoragePaths.planPaths(title, 1f, null, "mkv", emptyList(), 1L)
        val second = StoragePaths.planPaths(title, 1f, null, "mkv", listOf(first.fileName), 2L)
        assertTrue(byteSize(first.seriesFolder) <= StoragePaths.TITLE_MAX_BYTES)
        assertTrue(byteSize(first.fileName) <= 255)
        assertTrue(byteSize(second.fileName) <= 255)
        assertNotEquals(first.fileName, second.fileName)
    }

    @Test
    fun `judul episode panjang saat tanpa nomor tetap di bawah 255 byte`() {
        val longTitle = cp(0x3042).repeat(200)
        val plan = StoragePaths.planPaths(longTitle, null, longTitle, "mkv", emptyList(), 1L)
        assertTrue(byteSize(plan.fileName) <= 255)
    }

    // ------------------------------------------------------------ folder sementara

    @Test
    fun `folder sementara dan nama file sementara`() {
        assertEquals("tmp/7", StoragePaths.tempDir(7L))
        assertEquals("media.part", StoragePaths.TEMP_MEDIA_FILE_NAME)
    }

    @Test
    fun `taskId negatif ditolak`() {
        try {
            StoragePaths.tempDir(-1L)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun `nama segmen berurutan dan dipisah per track`() {
        assertEquals("t0_seg_00001", StoragePaths.segmentFileName(0, 1))
        assertEquals("t1_seg_00001", StoragePaths.segmentFileName(1, 1))
        assertEquals("t0_seg_00042", StoragePaths.segmentFileName(0, 42))
        assertEquals("t0_seg_123456", StoragePaths.segmentFileName(0, 123_456))
    }

    @Test
    fun `nama segmen mengurut benar secara alfabet sampai 99999`() {
        val names = listOf(9, 10, 100, 2).map { StoragePaths.segmentFileName(0, it) }
        assertEquals(listOf(2, 9, 10, 100).map { StoragePaths.segmentFileName(0, it) }, names.sorted())
    }

    @Test
    fun `indeks segmen negatif ditolak`() {
        try {
            StoragePaths.segmentFileName(0, -1)
            fail("seharusnya melempar IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    // ------------------------------------------------------------ file pendamping

    @Test
    fun `subtitle mengikuti nama video`() {
        assertEquals("Judul - E01.id.srt", StoragePaths.sidecarFileName("Judul - E01.mkv", "id", "srt"))
    }

    @Test
    fun `judul yang mengandung titik tidak terpotong`() {
        assertEquals("Mr. Robot - E01.id.srt", StoragePaths.sidecarFileName("Mr. Robot - E01.mkv", "ID", "srt"))
        assertEquals("Mr. Robot - E01.id.srt", StoragePaths.sidecarFileName("Mr. Robot - E01", "id", "srt"))
    }

    @Test
    fun `tanpa tag dan dengan tag atau ekstensi kotor`() {
        assertEquals("Judul - E01.srt", StoragePaths.sidecarFileName("Judul - E01.mkv", "", "srt"))
        assertEquals("Judul - E01.pt-br.srt", StoragePaths.sidecarFileName("Judul - E01.mkv", "pt-BR", ".SRT"))
        assertEquals("Judul - E01.ja.m4a", StoragePaths.sidecarFileName("Judul - E01.mp4", "ja", "m4a"))
        assertEquals("Judul - E01", StoragePaths.sidecarFileName("Judul - E01.mkv", "", ""))
    }
}
