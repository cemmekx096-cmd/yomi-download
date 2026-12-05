// app/src/test/java/id/yomi/app/download/tracks/MultiTrackProgressTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind.AUDIO
import id.yomi.app.download.model.TrackKind.SUBTITLE
import id.yomi.app.download.model.TrackKind.VIDEO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTrackProgressTest {

    private fun three() = MultiTrackProgress(listOf(AUDIO, SUBTITLE, VIDEO))

    @Test fun `awal nol dan track pertama yang berjalan`() {
        val p = three()
        assertEquals(0, p.percent())
        assertEquals(AUDIO, p.currentKind())
        assertFalse(p.allDone)
    }

    @Test fun `satu track memakai persen biasa`() {
        val p = MultiTrackProgress(listOf(VIDEO))
        p.update(0, 250, 1000)
        assertEquals(25, p.percent())
        p.update(0, 999, 1000)
        assertEquals(99, p.percent())
        p.finish(0, 1000)
        assertEquals(100, p.percent())
        assertTrue(p.allDone)
    }

    @Test fun `bobot perkiraan sebelum semua ukuran diketahui`() {
        val p = three()
        p.finish(0, 8_000) // audio selesai: 8 dari 100
        assertEquals(8, p.percent())
        p.finish(1, 2_000) // subtitle selesai: 2 lagi
        assertEquals(10, p.percent())
        assertEquals(VIDEO, p.currentKind())
    }

    @Test fun `bobot byte bila semua ukuran diketahui`() {
        val p = three()
        p.finish(0, 100)
        p.finish(1, 100)
        p.update(2, 400, 800) // 200 + 400 dari 1000 = 60
        assertEquals(60, p.percent())
        assertEquals(1000L, p.bytesTotal())
        assertEquals(600L, p.bytesDone())
    }

    @Test fun `persen tidak pernah turun walau bobot berganti`() {
        val p = three()
        p.finish(0, 8_000) // perkiraan: 8%
        p.finish(1, 2_000) // perkiraan: 10%
        assertEquals(10, p.percent())
        // video diketahui sangat besar: bobot byte membuat persen sebenarnya hanya sekitar 1%
        p.update(2, 0, 1_000_000)
        assertEquals(10, p.percent())
        // baru naik setelah benar-benar melewati
        p.update(2, 500_000, 1_000_000)
        assertTrue(p.percent() > 10)
    }

    @Test fun `tidak mencapai 100 sebelum semua selesai`() {
        val p = three()
        p.finish(0, 10)
        p.finish(1, 10)
        p.update(2, 1_000_000, 1_000_000)
        assertEquals(99, p.percent())
        p.finish(2, 1_000_000)
        assertEquals(100, p.percent())
    }

    @Test fun `track yang dilewati tidak dihitung`() {
        val p = three()
        p.skip(1)
        p.finish(0, 80)
        p.update(2, 0, 1000)
        // audio 80 dan video 1000 (bobot byte): 80 / 1080 = 7%
        assertEquals(7, p.percent())
        assertEquals(1080L, p.bytesTotal())
        p.finish(2, 1000)
        assertTrue(p.allDone)
        assertEquals(100, p.percent())
    }

    @Test fun `semua track dilewati tidak mengubah persen`() {
        val p = MultiTrackProgress(listOf(SUBTITLE))
        p.skip(0)
        assertTrue(p.allDone)
        assertEquals(0, p.percent())
    }

    @Test fun `jenis track berjalan berpindah mengikuti urutan`() {
        val p = three()
        assertEquals(AUDIO, p.currentKind())
        p.finish(0, 5)
        assertEquals(SUBTITLE, p.currentKind())
        p.skip(1)
        assertEquals(VIDEO, p.currentKind())
        p.finish(2, 5)
        assertNull(p.currentKind())
    }

    @Test fun `total belum diketahui bila ada track tanpa ukuran`() {
        val p = three()
        p.finish(0, 10)
        p.update(1, 5, null)
        assertNull(p.bytesTotal())
        assertEquals(15L, p.bytesDone())
    }

    @Test fun `pembaruan setelah selesai diabaikan`() {
        val p = MultiTrackProgress(listOf(AUDIO, VIDEO))
        p.finish(0, 100)
        p.update(0, 5, 10)
        assertEquals(100L, p.bytesDone())
    }

    @Test fun `byte melebihi total tidak melewati bobotnya`() {
        val p = MultiTrackProgress(listOf(VIDEO))
        p.update(0, 5_000, 1_000)
        assertEquals(99, p.percent())
    }

    @Test fun `nilai negatif diperlakukan nol`() {
        val p = MultiTrackProgress(listOf(VIDEO))
        p.update(0, -50, 100)
        assertEquals(0, p.bytesDone())
    }

    @Test(expected = IllegalArgumentException::class) fun `daftar track kosong ditolak`() {
        MultiTrackProgress(emptyList())
    }
}
