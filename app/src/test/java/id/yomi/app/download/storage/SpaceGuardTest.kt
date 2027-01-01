// path: app/src/test/java/id/yomi/app/download/storage/SpaceGuardTest.kt
package id.yomi.app.download.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpaceGuardTest {
    private val mb = 1024L * 1024
    private val gb = 1024L * mb
    private val margin = SpaceGuard.MARGIN_BYTES

    @Test fun `ruang lebih dari sisa ditambah margin cukup`() {
        assertEquals(0L, SpaceGuard.missingBytes(100 * mb, 100 * mb + margin))
        assertNull(SpaceGuard.pauseMessage(100 * mb, 100 * mb + margin))
        assertNull(SpaceGuard.pauseMessage(100 * mb, 5 * gb))
    }

    @Test fun `kurang satu byte dari batas sudah dianggap kurang`() {
        assertEquals(1L, SpaceGuard.missingBytes(100 * mb, 100 * mb + margin - 1))
        assertEquals("Ruang penyimpanan kurang 1 MB. Kosongkan ruang lalu lanjutkan.", SpaceGuard.pauseMessage(100 * mb, 100 * mb + margin - 1))
    }

    @Test fun `tidak ada sisa berarti tidak perlu ruang`() {
        assertNull(SpaceGuard.pauseMessage(0L, 0L))
        assertNull(SpaceGuard.pauseMessage(-5L, 0L))
    }

    @Test fun `ruang nol dengan sisa memberi jumlah kekurangan lengkap dengan margin`() {
        assertEquals(margin + 300 * mb, SpaceGuard.missingBytes(300 * mb, 0L))
    }

    @Test fun `margin bisa diatur`() {
        assertNull(SpaceGuard.pauseMessage(10, 10, marginBytes = 0))
        assertEquals(1L, SpaceGuard.missingBytes(10, 9, marginBytes = 0))
    }

    @Test fun `ukuran dibulatkan ke atas dalam MB di bawah 1 GB`() {
        assertEquals("1 MB", SpaceGuard.sizeText(1))
        assertEquals("1 MB", SpaceGuard.sizeText(mb))
        assertEquals("2 MB", SpaceGuard.sizeText(mb + 1))
        assertEquals("1023 MB", SpaceGuard.sizeText(gb - mb))
        assertEquals("1,0 GB", SpaceGuard.sizeText(gb - 1))
    }

    @Test fun `ukuran GB memakai satu desimal koma dibulatkan ke atas`() {
        assertEquals("1,0 GB", SpaceGuard.sizeText(gb))
        assertEquals("1,1 GB", SpaceGuard.sizeText(gb + 1))
        assertEquals("1,5 GB", SpaceGuard.sizeText(gb + gb / 2))
        assertEquals("12,0 GB", SpaceGuard.sizeText(12 * gb))
    }

    @Test fun `margin bawaan 64 MB`() {
        assertEquals(64 * mb, SpaceGuard.MARGIN_BYTES)
    }
}
