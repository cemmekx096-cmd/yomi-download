// app/src/test/java/id/yomi/app/download/http/RangeSinkTest.kt
package id.yomi.app.download.http

import java.io.File
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RangeSinkTest {

    private lateinit var dir: File

    @Before fun setUp() { dir = java.nio.file.Files.createTempDirectory("rangesink").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    @Test fun `file disiapkan sepanjang total`() {
        val f = File(dir, "a.bin")
        RangeSink(f, 100).use { assertEquals(100L, it.length()) }
        assertEquals(100L, f.length())
    }

    @Test fun `tulis tidak berurutan`() {
        val f = File(dir, "a.bin")
        RangeSink(f, 10).use {
            it.write(5, byteArrayOf(5, 6, 7, 8, 9), 0, 5)
            it.write(0, byteArrayOf(0, 1, 2, 3, 4), 0, 5)
            it.flush()
        }
        assertArrayEquals(byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), f.readBytes())
    }

    @Test fun `offset buffer dihormati`() {
        val f = File(dir, "a.bin")
        RangeSink(f, 3).use { it.write(0, byteArrayOf(9, 1, 2, 3, 9), 1, 3) }
        assertArrayEquals(byteArrayOf(1, 2, 3), f.readBytes())
    }

    @Test fun `file lebih panjang dipotong`() {
        val f = File(dir, "a.bin")
        f.writeBytes(ByteArray(50) { 1 })
        RangeSink(f, 20).close()
        assertEquals(20L, f.length())
    }

    @Test fun `isi lama dipertahankan saat dibuka ulang`() {
        val f = File(dir, "a.bin")
        RangeSink(f, 4).use { it.write(0, byteArrayOf(1, 2), 0, 2) }
        RangeSink(f, 4).use { it.write(2, byteArrayOf(3, 4), 0, 2) }
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), f.readBytes())
    }

    @Test fun `tanpa total tidak mengubah panjang`() {
        val f = File(dir, "a.bin")
        RangeSink(f, null).use { it.write(0, byteArrayOf(1, 2, 3), 0, 3) }
        assertEquals(3L, f.length())
    }

    @Test fun `close dua kali aman`() {
        val s = RangeSink(File(dir, "a.bin"), 1)
        s.close(); s.close()
    }
}
