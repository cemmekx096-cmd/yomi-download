// app/src/test/java/id/yomi/app/download/link/LinkExpiryInspectorTest.kt
package id.yomi.app.download.link

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkExpiryInspectorTest {

    // 2030-01-01T00:00:00Z
    private val future = 1_893_456_000L
    private val now = 1_700_000_000_000L // 2023-11

    private fun inspect(url: String) = LinkExpiryInspector.inspect(url, now)

    private fun b64(text: String) =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray())

    private fun jwt(payload: String) = "${b64("{\"alg\":\"none\"}")}.${b64(payload)}.sig"

    @Test fun `tanpa petunjuk jadi Unknown`() {
        assertEquals(LinkExpiry.Unknown, inspect("https://cdn.example.com/video.mp4"))
        assertEquals(LinkExpiry.Unknown, inspect("https://cdn.example.com/video.mp4?quality=720&id=abc"))
    }

    @Test fun `expires dalam detik`() {
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/v.mp4?expires=$future&sig=a"))
    }

    @Test fun `exp dan e dalam milidetik`() {
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/v.mp4?exp=${future * 1000}"))
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/v.mp4?e=$future"))
    }

    @Test fun `nama parameter tidak peka huruf besar`() {
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/v.mp4?Expires=$future"))
    }

    @Test fun `angka yang tidak masuk akal diabaikan`() {
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v.mp4?e=5"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v.mp4?exp=123456"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v.mp4?expires=abc"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v.mp4?e=99999999999999"))
    }

    @Test fun `sudah lewat`() {
        assertEquals(LinkExpiry.AlreadyExpired, inspect("https://x.com/v.mp4?expires=1600000000"))
    }

    @Test fun `tepat saat kedaluwarsa dianggap lewat`() {
        assertEquals(LinkExpiry.AlreadyExpired, LinkExpiryInspector.inspect("https://x.com/v?exp=1700000000", 1_700_000_000_000L))
    }

    @Test fun `fragmen dibuang`() {
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v.mp4#expires=$future"))
    }

    @Test fun `amz presigned`() {
        // 2030-01-01T00:00:00Z + 3600 detik
        val url = "https://b.s3.amazonaws.com/v.mp4?X-Amz-Date=20300101T000000Z&X-Amz-Expires=3600&X-Amz-Signature=ab"
        assertEquals(LinkExpiry.Known((future + 3600) * 1000), inspect(url))
    }

    @Test fun `goog presigned`() {
        val url = "https://storage.googleapis.com/v.mp4?X-Goog-Date=20300101T000000Z&X-Goog-Expires=600"
        assertEquals(LinkExpiry.Known((future + 600) * 1000), inspect(url))
    }

    @Test fun `amz tanpa tanggal atau format salah`() {
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?X-Amz-Expires=3600"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?X-Amz-Date=2030-01-01&X-Amz-Expires=3600"))
        assertNull(LinkExpiryInspector.parseCompactUtc("20301301T0000"))
    }

    @Test fun `jwt di query`() {
        val token = jwt("{\"sub\":\"1\",\"exp\":$future}")
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/v.mp4?token=$token"))
    }

    @Test fun `jwt di path`() {
        val token = jwt("{\"exp\": $future}")
        assertEquals(LinkExpiry.Known(future * 1000), inspect("https://x.com/stream/$token/index.m3u8"))
    }

    @Test fun `jwt rusak diabaikan`() {
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?token=aaa.bbb.ccc"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?token=a.b"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?token=${jwt("{\"sub\":\"1\"}")}"))
    }

    @Test fun `bila banyak petunjuk dipakai yang paling awal`() {
        val url = "https://x.com/v?expires=$future&exp=${future - 100}"
        assertEquals(LinkExpiry.Known((future - 100) * 1000), inspect(url))
    }

    @Test fun `url tidak biasa tidak crash`() {
        assertEquals(LinkExpiry.Unknown, inspect(""))
        assertEquals(LinkExpiry.Unknown, inspect("?"))
        assertEquals(LinkExpiry.Unknown, inspect("https://x.com/v?&&=&%ZZ=1"))
        assertEquals(LinkExpiry.Unknown, inspect("bukan url"))
    }

    @Test fun `base64url decoder`() {
        assertEquals("hello", String(Base64Url.decode("aGVsbG8")!!))
        assertEquals("hello", String(Base64Url.decode("aGVsbG8=")!!))
        assertEquals("??>", String(Base64Url.decode("Pz8-")!!))
        assertNull(Base64Url.decode("a"))
        assertNull(Base64Url.decode("ab+/"))
    }
}
