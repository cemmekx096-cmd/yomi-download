// app/src/test/java/id/yomi/app/download/hls/UrlResolverTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlResolverTest {

    private val base = "https://hls14.supervideocdn.site/tmp1/Ep7.abc.m3u8?token=1#frag"

    private fun r(ref: String, bareHosts: Boolean = true) = UrlResolver.resolve(base, ref, bareHosts)

    @Test fun `absolut dikembalikan apa adanya`() {
        assertEquals("http://lain.site/a.ts", r("http://lain.site/a.ts"))
        assertEquals("https://hls08.streamingcdn5.site/13793/x.ts", r("https://hls08.streamingcdn5.site/13793/x.ts"))
    }

    @Test fun `relatif sederhana`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/Ep7.abc0.ts", r("Ep7.abc0.ts"))
    }

    @Test fun `relatif dengan titik di nama tidak dianggap host`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/season.2.final.ts", r("season.2.final.ts"))
        assertEquals("https://hls14.supervideocdn.site/tmp1/v1.2.mp4/x.ts", r("v1.2.mp4/x.ts"))
    }

    @Test fun `tanpa skema dengan dua garis miring memakai skema dasar`() {
        assertEquals("https://cdn.lain.site/a/b.ts", r("//cdn.lain.site/a/b.ts"))
        assertEquals("http://cdn.lain.site/a.ts", UrlResolver.resolve("http://x.site/p.m3u8", "//cdn.lain.site/a.ts"))
    }

    @Test fun `host tanpa skema dan tanpa garis miring awal`() {
        assertEquals("https://hls08.streamingcdn5.site/13793/x.ts", r("hls08.streamingcdn5.site/13793/x.ts"))
        assertEquals("https://cdn.lain.site:8443/x.ts", r("cdn.lain.site:8443/x.ts"))
    }

    @Test fun `heuristik host bisa dimatikan`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/hls08.streamingcdn5.site/x.ts", r("hls08.streamingcdn5.site/x.ts", bareHosts = false))
    }

    @Test fun `heuristik host tidak salah untuk path biasa`() {
        assertFalse(UrlResolver.looksLikeBareHost("a/b.ts"))
        assertFalse(UrlResolver.looksLikeBareHost("seg0.ts"))
        assertFalse(UrlResolver.looksLikeBareHost("../x/y.ts"))
        assertFalse(UrlResolver.looksLikeBareHost("cdn.com/x.ts")) // hanya satu titik
        assertFalse(UrlResolver.looksLikeBareHost("a.b.mp4/x"))
        assertTrue(UrlResolver.looksLikeBareHost("a.b.site/x"))
    }

    @Test fun `dimulai garis miring`() {
        assertEquals("https://hls14.supervideocdn.site/root/a.ts", r("/root/a.ts"))
    }

    @Test fun `titik dan titik dua`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/sub/a.ts", r("./sub/a.ts"))
        assertEquals("https://hls14.supervideocdn.site/a.ts", r("../a.ts"))
        assertEquals("https://hls14.supervideocdn.site/a.ts", r("../../../a.ts"))
        assertEquals("https://hls14.supervideocdn.site/tmp1/b.ts", r("x/../b.ts"))
    }

    @Test fun `query dan fragmen pada rujukan dipertahankan`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/a.ts?k=1&t=2", r("a.ts?k=1&t=2"))
        assertEquals("https://hls14.supervideocdn.site/tmp1/Ep7.abc.m3u8?x=1", r("?x=1"))
    }

    @Test fun `query dasar tidak ikut ke hasil relatif`() {
        assertFalse(r("a.ts").contains("token"))
    }

    @Test fun `karakter ganjil di rujukan tidak membuat gagal`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/a b|c.ts", r("a b|c.ts"))
    }

    @Test fun `rujukan kosong menghasilkan dasar tanpa fragmen`() {
        assertEquals("https://hls14.supervideocdn.site/tmp1/Ep7.abc.m3u8?token=1", r("  "))
    }

    @Test fun `dasar tanpa path`() {
        assertEquals("https://host.site/a.ts", UrlResolver.resolve("https://host.site", "a.ts"))
    }

    // ------------------------------------------------------------ normalizeInput

    @Test fun `input lengkap dibiarkan`() {
        assertEquals("https://a.site/x.m3u8", UrlResolver.normalizeInput("https://a.site/x.m3u8"))
        assertEquals("http://a.site/x", UrlResolver.normalizeInput("  http://a.site/x \n"))
    }

    @Test fun `skema huruf besar dikecilkan`() {
        assertEquals("https://A.site/X", UrlResolver.normalizeInput("HTTPS://A.site/X"))
    }

    @Test fun `input tanpa skema diberi https`() {
        assertEquals("https://hls08.streamingcdn5.site/a/b.m3u8", UrlResolver.normalizeInput("hls08.streamingcdn5.site/a/b.m3u8"))
        assertEquals("https://cdn.site/x.mp4", UrlResolver.normalizeInput("//cdn.site/x.mp4"))
        assertEquals("https://cdn.site:8080/x", UrlResolver.normalizeInput("cdn.site:8080/x"))
    }

    @Test fun `kutip dan kurung sudut dibuang`() {
        assertEquals("https://a.site/x", UrlResolver.normalizeInput("\"https://a.site/x\""))
        assertEquals("https://a.site/x", UrlResolver.normalizeInput("<https://a.site/x>"))
    }

    @Test fun `input yang tidak bisa dipakai`() {
        assertNull(UrlResolver.normalizeInput(""))
        assertNull(UrlResolver.normalizeInput("   "))
        assertNull(UrlResolver.normalizeInput("ftp://a.site/x"))
        assertNull(UrlResolver.normalizeInput("kata biasa"))
        assertNull(UrlResolver.normalizeInput("https://a.site/x y"))
        assertNull(UrlResolver.normalizeInput("https://"))
        assertNull(UrlResolver.normalizeInput("hanyakata"))
        assertNull(UrlResolver.normalizeInput("file.mp4"))
    }
}
