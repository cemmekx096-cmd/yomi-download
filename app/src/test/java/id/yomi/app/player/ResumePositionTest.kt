// app/src/test/java/id/yomi/app/player/ResumePositionTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumePositionTest {

    private val dur = 1_000_000L

    @Test fun `tanpa permintaan dan tanpa simpanan mulai dari nol`() {
        assertEquals(0L, ResumePosition.start(null, null, dur))
    }

    @Test fun `posisi tersimpan dipakai bila tidak diminta`() {
        assertEquals(123_000L, ResumePosition.start(null, 123_000L, dur))
    }

    @Test fun `permintaan eksplisit menang atas simpanan`() {
        assertEquals(5_000L, ResumePosition.start(5_000L, 123_000L, dur))
        assertEquals(0L, ResumePosition.start(0L, 123_000L, dur))
    }

    @Test fun `posisi negatif menjadi nol`() {
        assertEquals(0L, ResumePosition.start(-5L, null, dur))
        assertEquals(0L, ResumePosition.start(null, -1L, dur))
    }

    @Test fun `posisi di ujung akhir diulang dari awal`() {
        assertEquals(0L, ResumePosition.start(null, dur - 5_000L, dur))
        assertEquals(0L, ResumePosition.start(null, dur, dur))
        assertEquals(0L, ResumePosition.start(null, dur + 500L, dur))
    }

    @Test fun `batas margin akhir tepat`() {
        assertEquals(0L, ResumePosition.start(null, dur - ResumePosition.END_MARGIN_MS, dur))
        assertEquals(dur - ResumePosition.END_MARGIN_MS - 1, ResumePosition.start(null, dur - ResumePosition.END_MARGIN_MS - 1, dur))
    }

    @Test fun `durasi belum diketahui memakai posisi apa adanya`() {
        assertEquals(500_000L, ResumePosition.start(null, 500_000L, 0L))
    }

    @Test fun `ditonton setelah melewati ambang`() {
        assertFalse(ResumePosition.isWatched(799_999L, dur))
        assertTrue(ResumePosition.isWatched(800_000L, dur))
        assertTrue(ResumePosition.isWatched(dur, dur))
    }

    @Test fun `ambang bisa diubah`() {
        assertTrue(ResumePosition.isWatched(500_000L, dur, thresholdPercent = 50))
        assertFalse(ResumePosition.isWatched(499_999L, dur, thresholdPercent = 50))
    }

    @Test fun `durasi tidak diketahui belum ditonton`() {
        assertFalse(ResumePosition.isWatched(10_000L, 0L))
        assertFalse(ResumePosition.isWatched(10_000L, -1L))
    }
}
