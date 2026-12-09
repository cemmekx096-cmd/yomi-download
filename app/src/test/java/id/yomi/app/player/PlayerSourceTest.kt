// app/src/test/java/id/yomi/app/player/PlayerSourceTest.kt
package id.yomi.app.player

import id.yomi.app.contract.StreamKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSourceTest {

    @Test fun `link m3u8 dianggap HLS`() {
        assertEquals(StreamKind.HLS, PlayerSources.guessKind("https://a.b/video/master.m3u8"))
        assertEquals(StreamKind.HLS, PlayerSources.guessKind("https://a.b/v/index.M3U8"))
    }

    @Test fun `m3u8 dengan query atau token tetap HLS`() {
        assertEquals(StreamKind.HLS, PlayerSources.guessKind("https://a.b/v/master.m3u8?token=abc&exp=1"))
    }

    @Test fun `m3u8 hanya di query bukan HLS`() {
        assertEquals(StreamKind.PROGRESSIVE, PlayerSources.guessKind("https://a.b/get?file=x.m3u8"))
        assertEquals(StreamKind.PROGRESSIVE, PlayerSources.guessKind("https://a.b/v.mp4#x.m3u8"))
    }

    @Test fun `m3u8 tanpa titik di path bukan HLS`() {
        assertEquals(StreamKind.PROGRESSIVE, PlayerSources.guessKind("https://a.b/m3u8/v.mp4"))
    }

    @Test fun `mp4 dan tanpa ekstensi progresif`() {
        assertEquals(StreamKind.PROGRESSIVE, PlayerSources.guessKind("https://a.b/v.mp4"))
        assertEquals(StreamKind.PROGRESSIVE, PlayerSources.guessKind("https://a.b/stream/123"))
    }

    @Test fun `petunjuk dari sumber menang atas tebakan`() {
        val s = PlayerSources.streaming("https://a.b/stream/123", emptyMap(), kindHint = StreamKind.HLS)
        assertEquals(StreamKind.HLS, s.kind)
        val p = PlayerSources.streaming("https://a.b/x.m3u8", emptyMap(), kindHint = StreamKind.PROGRESSIVE)
        assertEquals(StreamKind.PROGRESSIVE, p.kind)
    }

    @Test fun `streaming membawa header dan memangkas spasi`() {
        val s = PlayerSources.streaming("  https://a.b/v.mp4 ", mapOf("Referer" to "https://a.b/"))
        assertEquals("https://a.b/v.mp4", s.uri)
        assertEquals(mapOf("Referer" to "https://a.b/"), s.headers)
        assertFalse(s.isLocal)
    }

    @Test fun `file lokal progresif tanpa header`() {
        val s = PlayerSources.local("file:///data/v.mp4")
        assertTrue(s.isLocal)
        assertEquals(StreamKind.PROGRESSIVE, s.kind)
        assertTrue(s.headers.isEmpty())
    }

    @Test fun `petunjuk tipe hanya untuk HLS`() {
        assertEquals("application/x-mpegURL", PlayerSources.streaming("https://a.b/x.m3u8", emptyMap()).mimeTypeHint)
        assertNull(PlayerSources.streaming("https://a.b/x.mp4", emptyMap()).mimeTypeHint)
    }
}
