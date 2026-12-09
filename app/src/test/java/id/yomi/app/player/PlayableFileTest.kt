// app/src/test/java/id/yomi/app/player/PlayableFileTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayableFileTest {

    @Test fun `path kosong atau null bermasalah`() {
        assertTrue(PlayableFile.problem(null, true)!!.contains("tidak diketahui"))
        assertTrue(PlayableFile.problem("  ", true)!!.contains("tidak diketahui"))
    }

    @Test fun `file hilang bermasalah`() {
        assertTrue(PlayableFile.problem("/a/b.mp4", false)!!.contains("tidak ditemukan"))
    }

    @Test fun `file ada boleh diputar`() {
        assertNull(PlayableFile.problem("/a/b.mp4", true))
    }

    @Test fun `judul tanpa folder dan ekstensi`() {
        assertEquals("Naruto - Ep 01", PlayableFile.titleOf("/sdcard/Yomi/Naruto/Naruto - Ep 01.mp4"))
        assertEquals("a.b", PlayableFile.titleOf("/x/a.b.mkv"))
        assertEquals("video", PlayableFile.titleOf("/x/video"))
        assertEquals(".hidden", PlayableFile.titleOf("/x/.hidden"))
    }
}
