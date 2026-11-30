// app/src/test/java/id/yomi/app/download/progress/SpeedMeterTest.kt
package id.yomi.app.download.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedMeterTest {

    private var now = 100_000L
    private fun meter(window: Long = 5_000L) = SpeedMeter(window) { now }

    @Test fun `belum ada data`() {
        val m = meter()
        assertEquals(0L, m.bytesPerSec())
        assertNull(m.etaMs(1000))
    }

    @Test fun `sisa nol langsung selesai`() {
        assertEquals(0L, meter().etaMs(0))
    }

    @Test fun `satu potongan awal tidak melonjak`() {
        val m = meter()
        m.record(1_000_000)
        // rentang minimal 1 detik, jadi 1 MB/s bukan tak hingga
        assertEquals(1_000_000L, m.bytesPerSec())
    }

    @Test fun `kecepatan stabil`() {
        val m = meter()
        repeat(5) { m.record(100_000); now += 1000 }
        // 5 potongan dalam rentang 5 detik terakhir (pemotongan batas tepat 5000 ms masih ikut)
        assertEquals(100_000L, m.bytesPerSec())
    }

    @Test fun `data lama keluar dari jendela`() {
        val m = meter()
        m.record(1_000_000)
        now += 10_000
        assertEquals(0L, m.bytesPerSec())
    }

    @Test fun `perkiraan sisa waktu`() {
        val m = meter()
        m.record(1_000_000)
        now += 1000
        // 1 MB dalam 1 detik -> 500 KB sisa = 0.5 detik
        assertEquals(500L, m.etaMs(500_000))
    }

    @Test fun `bytes nol atau negatif diabaikan`() {
        val m = meter()
        m.record(0); m.record(-10)
        assertEquals(0L, m.bytesPerSec())
    }

    @Test fun `reset mengosongkan`() {
        val m = meter()
        m.record(5000)
        m.reset()
        assertEquals(0L, m.bytesPerSec())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `jendela nol ditolak`() {
        SpeedMeter(0) { now }
    }
}
