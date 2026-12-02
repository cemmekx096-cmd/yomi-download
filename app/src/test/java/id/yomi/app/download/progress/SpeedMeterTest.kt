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
        repeat(5) { i -> m.record(100_000); if (i < 4) now += 1000 }
        // 5 sampel tiap 1 detik; sampel tertua tidak dihitung: 400.000 byte dalam 4 detik
        assertEquals(100_000L, m.bytesPerSec())
    }

    @Test fun `sampel jarang tidak membengkakkan kecepatan`() {
        val m = meter()
        // 1000 byte per detik, dilaporkan tiap 500 ms selama 20 detik
        repeat(41) { m.record(500); if (it < 40) now += 500 }
        assertEquals(1000L, m.bytesPerSec())
    }

    @Test fun `diam sesaat menurunkan kecepatan`() {
        val m = meter()
        repeat(5) { i -> m.record(100_000); if (i < 4) now += 1000 }
        now += 1000 // satu detik tanpa data
        assertEquals(80_000L, m.bytesPerSec())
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
