// app/src/test/java/id/yomi/app/download/hls/SegmentStoreTest.kt
package id.yomi.app.download.hls

import java.io.File
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class SegmentStoreTest {

    private lateinit var root: File
    private lateinit var dir: File
    private lateinit var store: SegmentStore

    @Before fun setUp() {
        root = java.nio.file.Files.createTempDirectory("segstore").toFile()
        dir = File(root, "segments")
        store = SegmentStore(dir)
    }

    @After fun tearDown() { root.deleteRecursively() }

    @Test fun `folder belum ada tidak ada yang selesai`() {
        assertTrue(store.scanDone(5).isEmpty())
    }

    @Test fun `tulis lalu pindai`() {
        store.writeDone(0, ByteArray(10))
        store.writeDone(2, ByteArray(30))
        assertEquals(mapOf(0 to 10L, 2 to 30L), store.scanDone(4))
    }

    @Test fun `nama file memakai nol di depan`() {
        assertEquals("seg_00007", store.doneFile(7).name)
        assertEquals("seg_12345", store.doneFile(12345).name)
    }

    @Test fun `file kosong tidak dianggap selesai`() {
        store.writeDone(1, ByteArray(5))
        store.doneFile(1).writeBytes(ByteArray(0))
        assertTrue(store.scanDone(3).isEmpty())
    }

    @Test fun `sisa part dihapus saat pindai dan tidak dianggap selesai`() {
        dir.mkdirs()
        File(dir, "seg_00001.part").writeBytes(ByteArray(100))
        assertTrue(store.scanDone(3).isEmpty())
        assertFalse(File(dir, "seg_00001.part").exists())
    }

    @Test fun `indeks di luar jumlah diabaikan`() {
        store.writeDone(9, ByteArray(4))
        assertTrue(store.scanDone(3).isEmpty())
    }

    @Test fun `menulis ulang segmen mengganti isinya tanpa sisa part`() {
        store.writeDone(0, byteArrayOf(1, 2, 3))
        store.writeDone(0, byteArrayOf(9))
        assertArrayEquals(byteArrayOf(9), store.doneFile(0).readBytes())
        assertEquals(listOf("seg_00000"), dir.list()!!.sorted())
    }

    @Test fun `merge menyambung berurutan`() {
        store.writeDone(2, byteArrayOf(5, 6))
        store.writeDone(0, byteArrayOf(1, 2))
        store.writeDone(1, byteArrayOf(3, 4))
        val out = File(root, "out.bin")
        assertEquals(6L, store.merge(3, out))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6), out.readBytes())
    }

    @Test fun `merge menimpa hasil lama`() {
        val out = File(root, "out.bin")
        out.writeBytes(ByteArray(100) { 7 })
        store.writeDone(0, byteArrayOf(1))
        store.merge(1, out)
        assertArrayEquals(byteArrayOf(1), out.readBytes())
    }

    @Test fun `merge data besar`() {
        val big = ByteArray(1_000_000) { (it % 253).toByte() }
        store.writeDone(0, big)
        store.writeDone(1, big)
        val out = File(root, "out.bin")
        assertEquals(2_000_000L, store.merge(2, out))
        assertArrayEquals(big + big, out.readBytes())
    }

    @Test fun `merge gagal bila ada segmen hilang`() {
        store.writeDone(0, byteArrayOf(1))
        store.writeDone(2, byteArrayOf(3))
        try {
            store.merge(3, File(root, "out.bin"))
            fail("diharapkan IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("2 dari 3"))
        }
    }

    @Test fun `clear menghapus folder`() {
        store.writeDone(0, byteArrayOf(1))
        store.clear()
        assertFalse(dir.exists())
    }
}
