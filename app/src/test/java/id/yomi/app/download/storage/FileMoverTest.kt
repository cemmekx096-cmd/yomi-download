// app/src/test/java/id/yomi/app/download/storage/FileMoverTest.kt
package id.yomi.app.download.storage

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class FileMoverTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun fileWith(name: String, bytes: ByteArray, dir: File = tmp.root): File =
        File(dir, name).apply { parentFile.mkdirs(); writeBytes(bytes) }

    // ------------------------------------------------------------ move

    @Test
    fun `file dipindah dan sumber hilang`() {
        val source = fileWith("media.part", "isi video".toByteArray())
        val target = File(tmp.root, "hasil/Judul - E01.mp4")
        FileMover.move(source, target)
        assertEquals("isi video", target.readText())
        assertFalse(source.exists())
    }

    @Test
    fun `folder tujuan dibuat bila belum ada`() {
        val source = fileWith("a.part", byteArrayOf(1, 2, 3))
        val target = File(tmp.root, "x/y/z/a.mp4")
        FileMover.move(source, target)
        assertTrue(target.isFile)
    }

    @Test
    fun `tujuan yang sudah ada ditolak dan tidak ditimpa`() {
        val source = fileWith("a.part", "baru".toByteArray())
        val target = fileWith("a.mp4", "lama".toByteArray())
        try {
            FileMover.move(source, target)
            fail("seharusnya melempar IOException")
        } catch (_: IOException) {
        }
        assertEquals("lama", target.readText())
        assertTrue(source.exists())
    }

    @Test
    fun `sumber yang tidak ada ditolak`() {
        try {
            FileMover.move(File(tmp.root, "tidak-ada.part"), File(tmp.root, "t.mp4"))
            fail("seharusnya melempar IOException")
        } catch (_: IOException) {
        }
    }

    // ------------------------------------------------------------ jalur salin

    @Test
    fun `jalur salin memindahkan isi persis dan menghapus sumber`() {
        val bytes = ByteArray(1_000_000) { (it % 251).toByte() }
        val source = fileWith("big.part", bytes)
        val target = File(tmp.root, "out/big.mp4").apply { parentFile.mkdirs() }
        FileMover.copyThenDelete(source, target)
        assertArrayEquals(bytes, target.readBytes())
        assertFalse(source.exists())
    }

    @Test
    fun `jalur salin tidak meninggalkan file sementara`() {
        val source = fileWith("a.part", byteArrayOf(9))
        val target = File(tmp.root, "out/a.mp4").apply { parentFile.mkdirs() }
        FileMover.copyThenDelete(source, target)
        assertEquals(listOf("a.mp4"), target.parentFile.list()!!.toList())
    }

    @Test
    fun `jalur salin yang gagal membersihkan dan sumber tetap utuh`() {
        val source = fileWith("a.part", "penting".toByteArray())
        val target = File(tmp.root, "tidak-ada-folder/a.mp4") // folder induk tidak ada, salinan pasti gagal
        try {
            FileMover.copyThenDelete(source, target)
            fail("seharusnya melempar IOException")
        } catch (_: IOException) {
        }
        assertEquals("penting", source.readText())
        assertFalse(target.exists())
    }

    // ------------------------------------------------------------ uniqueTarget

    @Test
    fun `nama rencana yang bebas dipakai apa adanya`() {
        assertEquals("Judul - E01.mp4", FileMover.uniqueTarget(tmp.root, "Judul - E01.mp4").name)
    }

    @Test
    fun `nama yang sudah dipakai di disk diberi nomor`() {
        fileWith("Judul - E01.mp4", byteArrayOf(1))
        assertEquals("Judul - E01 (1).mp4", FileMover.uniqueTarget(tmp.root, "Judul - E01.mp4").name)
        fileWith("Judul - E01 (1).mp4", byteArrayOf(1))
        assertEquals("Judul - E01 (2).mp4", FileMover.uniqueTarget(tmp.root, "Judul - E01.mp4").name)
    }

    @Test
    fun `perbandingan nama tidak peka huruf besar kecil`() {
        fileWith("JUDUL - E01.MP4", byteArrayOf(1))
        assertEquals("Judul - E01 (1).mp4", FileMover.uniqueTarget(tmp.root, "Judul - E01.mp4").name)
    }

    @Test
    fun `judul yang mengandung titik dan folder yang belum ada`() {
        assertEquals("Mr. Robot - E01.mkv", FileMover.uniqueTarget(tmp.root, "Mr. Robot - E01.mkv").name)
        assertEquals("a.mp4", FileMover.uniqueTarget(File(tmp.root, "belum-ada"), "a.mp4").name)
    }

    @Test
    fun `nama tanpa ekstensi tetap bekerja`() {
        fileWith("polos", byteArrayOf(1))
        assertEquals("polos (1)", FileMover.uniqueTarget(tmp.root, "polos").name)
    }
}
