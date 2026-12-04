// app/src/test/java/id/yomi/app/download/hls/PngMaskStripperTest.kt
package id.yomi.app.download.hls

import id.yomi.app.download.testutil.FakePng
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PngMaskStripperTest {

    private val ts = FakePng.ts(20)

    private fun stripped(data: ByteArray): ByteArray {
        val r = PngMaskStripper.inspect(data)
        assertTrue("diharapkan Stripped, dapat $r", r is MaskResult.Stripped)
        return (r as MaskResult.Stripped).data
    }

    @Test fun `PNG palsu dibersihkan menjadi TS asli`() {
        assertArrayEquals(ts, stripped(FakePng.wrap(ts)))
    }

    @Test fun `byte 0xFF setelah IEND dilewati`() {
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, ffPadding = 7)))
    }

    @Test fun `byte penyela sebelum TS dilewati`() {
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, junk = 37)))
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, ffPadding = 3, junk = 4000)))
    }

    @Test fun `penyela lebih dari 4096 byte gagal`() {
        val r = PngMaskStripper.inspect(FakePng.wrap(ts, junk = 4200))
        assertTrue(r is MaskResult.Failed)
    }

    @Test fun `batas jendela pencarian tepat 4096 byte setelah CRC`() {
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, junk = 4095)))
        assertTrue(PngMaskStripper.inspect(FakePng.wrap(ts, junk = 4096)) is MaskResult.Failed)
    }

    @Test fun `padding 0xFF panjang tidak memakan jendela pencarian`() {
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, ffPadding = 6000)))
        assertArrayEquals(ts, stripped(FakePng.wrap(ts, ffPadding = 6000, junk = 4095)))
    }

    @Test fun `tanpa IEND gagal`() {
        val noIend = FakePng.wrap(ts).also { it[308] = 0x58 } // 8 magic + 300 gambar = awal "IEND"
        val r = PngMaskStripper.inspect(noIend)
        assertTrue(r is MaskResult.Failed)
    }

    @Test fun `kurang dari 3 paket TS gagal`() {
        assertTrue(PngMaskStripper.inspect(FakePng.wrap(FakePng.ts(2))) is MaskResult.Failed)
        assertArrayEquals(FakePng.ts(3), stripped(FakePng.wrap(FakePng.ts(3))))
    }

    @Test fun `byte 0x47 tunggal di penyela tidak dianggap awal TS`() {
        val wrapped = FakePng.wrap(ts, junk = 20)
        val tsStart = wrapped.size - ts.size
        wrapped[tsStart - 10] = 0x47 // kebetulan 0x47, tetapi tidak berulang tiap 188 byte
        assertArrayEquals(ts, stripped(wrapped))
    }

    @Test fun `TS asli tidak diubah`() {
        assertSame(MaskResult.AlreadyTs, PngMaskStripper.inspect(ts))
        assertSame(ts, PngMaskStripper.process(ts))
    }

    @Test fun `data tak dikenal dibiarkan`() {
        val other = ByteArray(500) { 5 }
        assertSame(MaskResult.Unknown, PngMaskStripper.inspect(other))
        assertSame(other, PngMaskStripper.process(other))
        assertSame(MaskResult.Unknown, PngMaskStripper.inspect(ByteArray(0)))
    }

    @Test fun `data lebih pendek dari tanda tangan PNG tidak dianggap PNG`() {
        assertSame(MaskResult.Unknown, PngMaskStripper.inspect(byteArrayOf(0x89.toByte(), 0x50)))
    }

    @Test fun `process mengembalikan TS bersih untuk PNG palsu`() {
        assertArrayEquals(ts, PngMaskStripper.process(FakePng.wrap(ts)))
    }

    @Test fun `process melempar bila PNG palsu tidak bisa dibersihkan`() {
        try {
            PngMaskStripper.process(FakePng.wrap(ts, junk = 5000))
            fail("diharapkan SegmentPostProcessException")
        } catch (e: SegmentPostProcessException) {
            assertTrue(e.message!!.contains("PNG"))
        }
    }

    @Test fun `hasil tidak berbagi array dengan masukan`() {
        val wrapped = FakePng.wrap(ts)
        val out = stripped(wrapped)
        out[0] = 0
        assertEquals(0x47.toByte(), wrapped[wrapped.size - ts.size])
    }
}
