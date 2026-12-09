// app/src/test/java/id/yomi/app/player/PlayerInputTest.kt
package id.yomi.app.player

import id.yomi.app.contract.StreamKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerInputTest {

    private fun ok(r: PlayerInputResult) = (r as PlayerInputResult.Ok).source
    private fun bad(r: PlayerInputResult) = (r as PlayerInputResult.Bad).message

    @Test fun `link kosong ditolak`() {
        assertTrue(bad(PlayerInput.build("  ", "")).contains("Tempel"))
    }

    @Test fun `link bukan http ditolak`() {
        assertTrue(bad(PlayerInput.build("ftp://a.b/x.mp4", "")).contains("http"))
        assertTrue(bad(PlayerInput.build("a.b/x.mp4", "")).contains("http"))
    }

    @Test fun `link https diterima dan jenisnya ditebak`() {
        val s = ok(PlayerInput.build(" HTTPS://a.b/x.m3u8?t=1 ", ""))
        assertEquals("HTTPS://a.b/x.m3u8?t=1", s.uri)
        assertEquals(StreamKind.HLS, s.kind)
    }

    @Test fun `header dibaca satu per baris`() {
        val s = ok(PlayerInput.build("https://a.b/x.mp4", "Referer: https://a.b/\n\nUser-Agent: Yomi\n"))
        assertEquals(mapOf("Referer" to "https://a.b/", "User-Agent" to "Yomi"), s.headers)
    }

    @Test fun `nilai header boleh memuat titik dua`() {
        val s = ok(PlayerInput.build("https://a.b/x.mp4", "Referer: https://a.b:8080/x"))
        assertEquals("https://a.b:8080/x", s.headers["Referer"])
    }

    @Test fun `header tanpa titik dua atau kosong ditolak dengan nomor baris`() {
        assertTrue(bad(PlayerInput.build("https://a.b/x.mp4", "Referer: ok\nsalah")).contains("baris 2"))
        assertTrue(bad(PlayerInput.build("https://a.b/x.mp4", "Referer:")).contains("baris 1"))
        assertTrue(bad(PlayerInput.build("https://a.b/x.mp4", ": nilai")).contains("baris 1"))
        assertTrue(bad(PlayerInput.build("https://a.b/x.mp4", "Nama Ber Spasi: x")).contains("baris 1"))
    }

    @Test fun `nama yang sama terakhir menang`() {
        val s = ok(PlayerInput.build("https://a.b/x.mp4", "A: 1\nA: 2"))
        assertEquals("2", s.headers["A"])
    }

    @Test fun `judul dari path atau host`() {
        assertEquals("ep1.mp4", PlayerInput.titleOf("https://a.b/v/ep1.mp4?x=1"))
        assertEquals("a.b", PlayerInput.titleOf("https://a.b/"))
        assertEquals("a.b", PlayerInput.titleOf("https://a.b"))
    }
}
