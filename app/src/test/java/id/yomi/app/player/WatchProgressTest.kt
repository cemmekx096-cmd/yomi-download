// app/src/test/java/id/yomi/app/player/WatchProgressTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchProgressTest {

    private val dur = 1_000_000L

    @Test fun `kodek bolak-balik`() {
        val p = WatchProgress(12_345L, dur, 99L, watched = true)
        assertEquals(p, WatchProgressCodec.decode(WatchProgressCodec.encode(p)))
        val q = WatchProgress(1L, 2L, 3L, watched = false)
        assertEquals(q, WatchProgressCodec.decode(WatchProgressCodec.encode(q)))
    }

    @Test fun `teks rusak ditolak`() {
        assertNull(WatchProgressCodec.decode(null))
        assertNull(WatchProgressCodec.decode(""))
        assertNull(WatchProgressCodec.decode("v1|1|2|3"))
        assertNull(WatchProgressCodec.decode("v2|1|2|3|0"))
        assertNull(WatchProgressCodec.decode("v1|a|2|3|0"))
        assertNull(WatchProgressCodec.decode("v1|-1|2|3|0"))
        assertNull(WatchProgressCodec.decode("v1|1|2|3|9"))
    }

    @Test fun `posisi biasa disimpan apa adanya`() {
        val p = WatchRules.toStore(300_000L, dur, 5L, ended = false)!!
        assertEquals(WatchProgress(300_000L, dur, 5L, false), p)
    }

    @Test fun `posisi terlalu awal membuang catatan`() {
        assertNull(WatchRules.toStore(4_999L, dur, 5L, ended = false))
        assertEquals(5_000L, WatchRules.toStore(5_000L, dur, 5L, ended = false)!!.positionMs)
    }

    @Test fun `melewati ambang atau selesai menjadi ditonton dengan posisi nol`() {
        val a = WatchRules.toStore(800_000L, dur, 5L, ended = false)!!
        assertEquals(WatchProgress(0L, dur, 5L, true), a)
        val b = WatchRules.toStore(10_000L, dur, 5L, ended = true)!!
        assertTrue(b.watched)
        assertEquals(0L, b.positionMs)
        assertFalse(WatchRules.toStore(799_999L, dur, 5L, ended = false)!!.watched)
    }

    @Test fun `durasi belum diketahui tidak dianggap ditonton`() {
        val p = WatchRules.toStore(60_000L, 0L, 5L, ended = false)!!
        assertFalse(p.watched)
        assertEquals(60_000L, p.positionMs)
    }

    @Test fun `posisi mulai dari catatan`() {
        assertEquals(0L, WatchRules.startFrom(null))
        assertEquals(0L, WatchRules.startFrom(WatchProgress(0L, dur, 1L, true)))
        assertEquals(0L, WatchRules.startFrom(WatchProgress(500_000L, dur, 1L, true)))
        assertEquals(120_000L, WatchRules.startFrom(WatchProgress(120_000L, dur, 1L)))
        // dekat akhir: diulang dari awal
        assertEquals(0L, WatchRules.startFrom(WatchProgress(dur - 3_000L, dur, 1L)))
    }

    @Test fun `pemangkasan membuang yang terlama`() {
        val m = mapOf("a" to 30L, "b" to 10L, "c" to 20L, "d" to 40L)
        assertEquals(listOf("b", "c"), WatchRules.keysToPrune(m, 2))
        assertEquals(emptyList<String>(), WatchRules.keysToPrune(m, 4))
        assertEquals(emptyList<String>(), WatchRules.keysToPrune(m, 10))
    }

    @Test fun `penyimpanan berkala dibatasi`() {
        val t = SaveThrottle(5_000L)
        assertTrue(t.shouldSave(60_000L, true, 1_000L))
        assertFalse(t.shouldSave(61_000L, true, 3_000L))
        assertTrue(t.shouldSave(66_000L, true, 6_000L))
        assertFalse(t.shouldSave(70_000L, true, 6_500L))
    }

    @Test fun `tidak menyimpan saat jeda atau posisi awal`() {
        val t = SaveThrottle(5_000L)
        assertFalse(t.shouldSave(60_000L, false, 1_000L))
        assertFalse(t.shouldSave(1_000L, true, 1_000L))
        assertTrue(t.shouldSave(60_000L, true, 1_001L))
    }

    @Test fun `reset memulai jadwal ulang`() {
        val t = SaveThrottle(5_000L)
        assertTrue(t.shouldSave(60_000L, true, 1_000L))
        t.reset()
        assertTrue(t.shouldSave(60_000L, true, 1_100L))
    }

    @Test fun `penyimpan memori bekerja`() {
        val s = InMemoryWatchStore()
        s.put("k", WatchProgress(1, 2, 3))
        assertEquals(WatchProgress(1, 2, 3), s.get("k"))
        s.remove("k")
        assertNull(s.get("k"))
    }
}
