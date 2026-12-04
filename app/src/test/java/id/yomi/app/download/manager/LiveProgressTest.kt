// app/src/test/java/id/yomi/app/download/manager/LiveProgressTest.kt
package id.yomi.app.download.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveProgressTest {

    private var now = 100_000L
    private fun live() = LiveProgress({ now })

    @Test fun `tanpa data kecepatan nol dan eta kosong`() {
        val l = live()
        assertEquals(0L, l.speedBytesPerSec(1))
        assertNull(l.etaSeconds(1))
    }

    @Test fun `pembaruan pertama tidak dihitung sebagai kecepatan`() {
        val l = live()
        l.update(1, 5_000_000, 10_000_000) // lanjut dari 5 MB
        assertEquals(0L, l.speedBytesPerSec(1))
    }

    @Test fun `kecepatan dari selisih byte`() {
        val l = live()
        l.update(1, 0, 10_000)
        now += 1000; l.update(1, 1000, 10_000)
        now += 1000; l.update(1, 2000, 10_000)
        assertEquals(1000L, l.speedBytesPerSec(1))
    }

    @Test fun `eta dalam detik dibulatkan ke atas`() {
        val l = live()
        l.update(1, 0, 10_000)
        now += 1000; l.update(1, 1000, 10_000)
        // 9000 byte tersisa pada ~1000 B/s
        assertEquals(9L, l.etaSeconds(1))
    }

    @Test fun `ukuran tidak diketahui eta kosong`() {
        val l = live()
        l.update(1, 0, null)
        now += 1000; l.update(1, 1000, null)
        assertNull(l.etaSeconds(1))
    }

    @Test fun `byte mundur tidak membuat kecepatan negatif`() {
        val l = live()
        l.update(1, 5000, 10_000)
        now += 1000; l.update(1, 0, 10_000)
        assertTrue(l.speedBytesPerSec(1) >= 0)
    }

    @Test fun `versi naik saat update dan remove`() {
        val l = live()
        val v0 = l.version.value
        l.update(1, 0, 1)
        val v1 = l.version.value
        assertTrue(v1 > v0)
        l.remove(1)
        assertTrue(l.version.value > v1)
        val v2 = l.version.value
        l.remove(1) // sudah tidak ada
        assertEquals(v2, l.version.value)
    }

    @Test fun `remove menghapus data`() {
        val l = live()
        l.update(1, 0, 100)
        now += 1000; l.update(1, 500, 100)
        l.remove(1)
        assertEquals(0L, l.speedBytesPerSec(1))
        assertNull(l.etaSeconds(1))
    }

    @Test fun `task berbeda terpisah`() {
        val l = live()
        l.update(1, 0, 100); l.update(2, 0, 100)
        now += 1000; l.update(1, 800, 100)
        assertEquals(800L, l.speedBytesPerSec(1))
        assertEquals(0L, l.speedBytesPerSec(2))
    }

    @Test fun `snapshot kosong bila belum ada data`() {
        assertNull(live().snapshot(1))
    }

    @Test fun `snapshot memuat byte total kecepatan dan eta`() {
        val l = live()
        l.update(1, 0, 10_000)
        now += 1000; l.update(1, 1000, 10_000)
        val s = l.snapshot(1)!!
        assertEquals(1000L, s.bytesDone)
        assertEquals(10_000L, s.bytesTotal)
        assertEquals(1000L, s.speedBytesPerSec)
        assertEquals(9L, s.etaSeconds)
    }

    @Test fun `snapshot dengan total tidak diketahui`() {
        val l = live()
        l.update(1, 500, null)
        val s = l.snapshot(1)!!
        assertEquals(500L, s.bytesDone)
        assertNull(s.bytesTotal)
        assertNull(s.etaSeconds)
    }

    @Test fun `snapshot hilang setelah remove`() {
        val l = live()
        l.update(1, 5, 10)
        l.remove(1)
        assertNull(l.snapshot(1))
    }
}
