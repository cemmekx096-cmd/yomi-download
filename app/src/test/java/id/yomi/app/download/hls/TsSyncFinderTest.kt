// app/src/test/java/id/yomi/app/download/hls/TsSyncFinderTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertEquals
import org.junit.Test

class TsSyncFinderTest {

    /** Data TS buatan: tiap paket diawali 0x47, sisanya 0x00 (jadi 0x47 hanya muncul di awal paket). */
    private fun ts(packets: Int): ByteArray = ByteArray(packets * 188).also { for (i in 0 until packets) it[i * 188] = 0x47 }

    private fun noise(size: Int, seed: Int = 1): ByteArray {
        val random = java.util.Random(seed.toLong())
        return ByteArray(size).also { random.nextBytes(it); for (i in it.indices) if (it[i] == 0x47.toByte()) it[i] = 0x11 }
    }

    @Test fun `data TS bersih dimulai dari nol`() {
        assertEquals(0, TsSyncFinder.findStart(ts(20)))
    }

    @Test fun `awalan pendek dilewati`() {
        val data = ByteArray(8) { 0x89.toByte() } + ts(20)
        assertEquals(8, TsSyncFinder.findStart(data))
    }

    @Test fun `awalan panjang berisi derau dilewati`() {
        val prefix = noise(3000)
        assertEquals(3000, TsSyncFinder.findStart(prefix + ts(20)))
    }

    @Test fun `byte 0x47 acak di awalan tidak mengecoh`() {
        val prefix = noise(1000)
        prefix[10] = 0x47
        prefix[198] = 0x47 // berjarak 188 tetapi hanya dua kali
        prefix[386] = 0x47
        assertEquals(1000, TsSyncFinder.findStart(prefix + ts(20)))
    }

    @Test fun `awalan yang meniru paket TS kurang dari lima kali tidak mengecoh`() {
        val prefix = ByteArray(188 * 3 + 5)
        for (i in 0 until 3) prefix[i * 188] = 0x47
        assertEquals(prefix.size, TsSyncFinder.findStart(prefix + ts(20)))
    }

    @Test fun `bukan TS mengembalikan minus satu`() {
        assertEquals(-1, TsSyncFinder.findStart(noise(10_000)))
        assertEquals(-1, TsSyncFinder.findStart(ByteArray(0)))
    }

    @Test fun `data lebih pendek dari konfirmasi memakai paket yang ada`() {
        assertEquals(5, TsSyncFinder.findStart(ByteArray(5) + ts(2)))
        assertEquals(0, TsSyncFinder.findStart(ts(2)))
    }

    @Test fun `satu paket penuh di awal diterima`() {
        assertEquals(0, TsSyncFinder.findStart(ts(1)))
    }

    @Test fun `satu paket penuh setelah awalan tidak diterima`() {
        assertEquals(-1, TsSyncFinder.findStart(ByteArray(4) + ts(1)))
    }

    @Test fun `ekor paket tidak penuh tidak mengganggu`() {
        val data = ts(10) + ByteArray(50)
        assertEquals(0, TsSyncFinder.findStart(data))
    }

    @Test fun `pencarian dibatasi maxOffset`() {
        val data = noise(5000) + ts(20)
        assertEquals(-1, TsSyncFinder.findStart(data, maxOffset = 1000))
        assertEquals(5000, TsSyncFinder.findStart(data, maxOffset = 6000))
    }

    @Test fun `length membatasi byte yang dianggap valid`() {
        val data = ts(20)
        assertEquals(-1, TsSyncFinder.findStart(data, length = 0))
        assertEquals(0, TsSyncFinder.findStart(data, length = 188 * 6))
    }

    @Test fun `jumlah konfirmasi bisa diatur`() {
        val prefix = ByteArray(188 * 3 + 5).also { for (i in 0 until 3) it[i * 188] = 0x47 }
        val data = prefix + ts(20)
        assertEquals(0, TsSyncFinder.findStart(data, confirmPackets = 3))
        assertEquals(prefix.size, TsSyncFinder.findStart(data, confirmPackets = 5))
    }
}
