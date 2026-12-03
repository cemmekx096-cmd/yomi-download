// app/src/test/java/id/yomi/app/download/hls/HlsSupportTest.kt
package id.yomi.app.download.hls

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsSupportTest {

    private fun playlist(body: String, endList: Boolean = true): MediaPlaylist {
        val text = "#EXTM3U\n$body\n" + if (endList) "#EXT-X-ENDLIST" else ""
        val outcome = M3u8Parser.parse(text, "https://cdn.site/p/index.m3u8") as ParseOutcome.Success
        return outcome.playlist as MediaPlaylist
    }

    @Test fun `playlist VOD biasa didukung`() {
        assertNull(HlsSupport.check(playlist("#EXTINF:4,\na.ts")))
    }

    @Test fun `playlist live ditolak dengan pesan jelas`() {
        val message = HlsSupport.check(playlist("#EXTINF:4,\na.ts", endList = false))
        assertNotNull(message)
        assertTrue(message!!.contains("live"))
    }

    @Test fun `AES-128 dengan kunci didukung`() {
        assertNull(HlsSupport.check(playlist("#EXT-X-KEY:METHOD=AES-128,URI=\"k.bin\"\n#EXTINF:4,\na.ts")))
    }

    @Test fun `AES-128 dengan KEYFORMAT identity didukung`() {
        assertNull(HlsSupport.check(playlist("#EXT-X-KEY:METHOD=AES-128,URI=\"k.bin\",KEYFORMAT=\"identity\"\n#EXTINF:4,\na.ts")))
    }

    @Test fun `SAMPLE-AES ditolak`() {
        val message = HlsSupport.check(playlist("#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"k\"\n#EXTINF:4,\na.ts"))
        assertTrue(message!!.contains("SAMPLE-AES"))
    }

    @Test fun `KEYFORMAT selain identity ditolak`() {
        val message = HlsSupport.check(
            playlist("#EXT-X-KEY:METHOD=AES-128,URI=\"k\",KEYFORMAT=\"com.apple.streamingkeydelivery\"\n#EXTINF:4,\na.ts"),
        )
        assertTrue(message!!.contains("com.apple.streamingkeydelivery"))
    }

    @Test fun `kunci tanpa alamat ditolak`() {
        assertNotNull(HlsSupport.check(playlist("#EXT-X-KEY:METHOD=AES-128\n#EXTINF:4,\na.ts")))
    }

    @Test fun `fMP4 ditolak di D4 dan diterima bila diizinkan`() {
        val p = playlist("#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4,\na.m4s")
        assertTrue(HlsSupport.check(p)!!.contains("fMP4"))
        assertNull(HlsSupport.check(p, allowFmp4 = true))
    }

    @Test fun `kunci yang dimatikan NONE tidak menghalangi`() {
        assertNull(HlsSupport.check(playlist("#EXT-X-KEY:METHOD=NONE\n#EXTINF:4,\na.ts")))
    }
}
