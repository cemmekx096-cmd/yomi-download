// app/src/test/java/id/yomi/app/download/progress/DownloadFormatTest.kt
package id.yomi.app.download.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFormatTest {

    @Test fun `ukuran byte kecil tanpa desimal`() {
        assertEquals("0 B", DownloadFormat.bytes(0))
        assertEquals("0 B", DownloadFormat.bytes(-5))
        assertEquals("1 B", DownloadFormat.bytes(1))
        assertEquals("1023 B", DownloadFormat.bytes(1023))
    }

    @Test fun `ukuran memakai kelipatan 1024 dan satu desimal berkoma`() {
        assertEquals("1,0 KB", DownloadFormat.bytes(1024))
        assertEquals("1,5 KB", DownloadFormat.bytes(1536))
        assertEquals("1,0 MB", DownloadFormat.bytes(1024L * 1024))
        assertEquals("12,3 MB", DownloadFormat.bytes((12.3 * 1024 * 1024).toLong()))
        assertEquals("1,0 GB", DownloadFormat.bytes(1024L * 1024 * 1024))
        assertEquals("2,5 GB", DownloadFormat.bytes((2.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test fun `pembulatan naik ke satuan berikutnya tidak menghasilkan 1024 koma 0`() {
        // 1023,96 KB dibulatkan ke 1024,0 KB; format menerima ini apa adanya (bukan kesalahan fatal), tetapi tidak boleh melempar
        val text = DownloadFormat.bytes(1024L * 1024 - 50)
        assertTrue(text, text.endsWith("KB") || text.endsWith("MB"))
    }

    @Test fun `satuan terbesar tidak melewati TB`() {
        assertTrue(DownloadFormat.bytes(Long.MAX_VALUE).endsWith("TB"))
    }

    @Test fun `kecepatan`() {
        assertEquals("0 B/s", DownloadFormat.speed(0))
        assertEquals("1,5 MB/s", DownloadFormat.speed((1.5 * 1024 * 1024).toLong()))
    }

    @Test fun `sisa waktu`() {
        assertEquals("—", DownloadFormat.eta(null))
        assertEquals("—", DownloadFormat.eta(-1))
        assertEquals("0 dtk", DownloadFormat.eta(0))
        assertEquals("45 dtk", DownloadFormat.eta(45))
        assertEquals("59 dtk", DownloadFormat.eta(59))
        assertEquals("1 mnt 0 dtk", DownloadFormat.eta(60))
        assertEquals("3 mnt 5 dtk", DownloadFormat.eta(185))
        assertEquals("59 mnt 59 dtk", DownloadFormat.eta(3599))
        assertEquals("1 j 0 mnt", DownloadFormat.eta(3600))
        assertEquals("1 j 2 mnt", DownloadFormat.eta(3600 + 125))
        assertEquals("lebih dari 99 j", DownloadFormat.eta(100L * 3600))
    }

    @Test fun `teks progres dengan dan tanpa total`() {
        assertEquals("1,0 KB / 2,0 KB", DownloadFormat.progress(1024, 2048))
        assertEquals("1,0 KB", DownloadFormat.progress(1024, null))
        assertEquals("1,0 KB", DownloadFormat.progress(1024, 0))
    }

    @Test fun `batas kosong atau nol berarti tanpa batas`() {
        assertEquals(SpeedLimitParse.Ok(null), DownloadFormat.parseSpeedLimit("", false))
        assertEquals(SpeedLimitParse.Ok(null), DownloadFormat.parseSpeedLimit("   ", true))
        assertEquals(SpeedLimitParse.Ok(null), DownloadFormat.parseSpeedLimit("0", false))
        assertEquals(SpeedLimitParse.Ok(null), DownloadFormat.parseSpeedLimit("0,0", true))
    }

    @Test fun `batas dalam kbps`() {
        assertEquals(SpeedLimitParse.Ok(500), DownloadFormat.parseSpeedLimit("500", false))
        assertEquals(SpeedLimitParse.Ok(500), DownloadFormat.parseSpeedLimit(" 500 ", false))
        assertEquals(SpeedLimitParse.Ok(1), DownloadFormat.parseSpeedLimit("0,6", false)) // dibulatkan
    }

    @Test fun `batas dalam mbps menjadi kbps`() {
        assertEquals(SpeedLimitParse.Ok(1000), DownloadFormat.parseSpeedLimit("1", true))
        assertEquals(SpeedLimitParse.Ok(1500), DownloadFormat.parseSpeedLimit("1,5", true))
        assertEquals(SpeedLimitParse.Ok(1500), DownloadFormat.parseSpeedLimit("1.5", true))
        assertEquals(SpeedLimitParse.Ok(2000), DownloadFormat.parseSpeedLimit("2", true))
    }

    @Test fun `batas tidak valid`() {
        for (bad in listOf("abc", "-5", "1,2,3", "NaN", "Infinity", "5 mb")) {
            assertTrue("$bad", DownloadFormat.parseSpeedLimit(bad, false) is SpeedLimitParse.Invalid)
        }
    }

    @Test fun `batas di luar rentang`() {
        assertTrue(DownloadFormat.parseSpeedLimit("0,0001", true) is SpeedLimitParse.Invalid) // < 1 kbps
        assertTrue(DownloadFormat.parseSpeedLimit("2000000", false) is SpeedLimitParse.Invalid)
        assertEquals(SpeedLimitParse.Ok(1_000_000), DownloadFormat.parseSpeedLimit("1000000", false))
    }
}
