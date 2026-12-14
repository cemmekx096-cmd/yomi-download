// app/src/test/java/id/yomi/app/player/NonMediaLinksTest.kt
package id.yomi.app.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NonMediaLinksTest {
    @Test fun megaHostsAreNotMedia() {
        assertFalse(NonMediaLinks.isMedia("https://mega.nz/file/abc#key"))
        assertFalse(NonMediaLinks.isMedia("https://www.mega.nz/file/abc"))
        assertFalse(NonMediaLinks.isMedia("https://mega.co.nz/#!abc"))
        assertFalse(NonMediaLinks.isMedia("https://MEGA.IO/x"))
    }

    @Test fun ordinaryVideoLinksAreMedia() {
        assertTrue(NonMediaLinks.isMedia("https://cdn.example.com/v/master.m3u8"))
        assertTrue(NonMediaLinks.isMedia("https://r1.googlevideo.com/videoplayback?x=1"))
    }

    @Test fun lookalikeHostsAreMedia() {
        assertTrue(NonMediaLinks.isMedia("https://notmega.nz/x"))
        assertTrue(NonMediaLinks.isMedia("https://mega.nz.evil.net/x"))
    }

    @Test fun unparsableUrlIsKept() {
        assertTrue(NonMediaLinks.isMedia("bukan-alamat"))
        assertTrue(NonMediaLinks.isMedia(""))
    }
}
