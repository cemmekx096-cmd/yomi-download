// app/src/test/java/id/yomi/app/player/EpisodeProgressViewTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeProgressViewTest {

    @Test fun `tanpa catatan tidak ada tampilan`() {
        assertNull(EpisodeProgressView.of(null))
    }

    @Test fun `ditonton`() {
        val v = EpisodeProgressView.of(WatchProgress(0L, 1_450_000L, 1L, watched = true))!!
        assertEquals("Ditonton ✓", v.text)
        assertTrue(v.watched)
        assertNull(v.fraction)
    }

    @Test fun `sebagian dengan durasi`() {
        val v = EpisodeProgressView.of(WatchProgress(723_000L, 1_450_000L, 1L))!!
        assertEquals("Lanjut 12:03 / 24:10", v.text)
        assertFalse(v.watched)
        assertEquals(0.4986f, v.fraction!!, 0.001f)
    }

    @Test fun `sebagian tanpa durasi`() {
        val v = EpisodeProgressView.of(WatchProgress(90_000L, 0L, 1L))!!
        assertEquals("Lanjut 1:30", v.text)
        assertNull(v.fraction)
    }

    @Test fun `pecahan dibatasi 0 sampai 1`() {
        assertEquals(1f, EpisodeProgressView.of(WatchProgress(2_000_000L, 1_000_000L, 1L))!!.fraction!!, 0f)
        assertEquals(0f, EpisodeProgressView.of(WatchProgress(0L, 1_000_000L, 1L))!!.fraction!!, 0f)
    }
}
