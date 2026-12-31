// app/src/test/java/id/yomi/app/adapter/PlayDecisionTest.kt
package id.yomi.app.adapter

import id.yomi.app.adapter.PlayDecision.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayDecisionTest {

    @Test fun `episode lokal selalu diputar dari alamat dokumennya`() {
        assertEquals(Kind.LOCAL, PlayDecision.kindOf("local/content://x/doc", hasDownloadedFile = false))
        assertEquals(Kind.LOCAL, PlayDecision.kindOf("local/content://x/doc", hasDownloadedFile = true))
    }

    @Test fun `file hasil unduhan didahulukan daripada streaming`() {
        assertEquals(Kind.FILE, PlayDecision.kindOf("kisskh//ep/1", hasDownloadedFile = true))
    }

    @Test fun `tanpa file, episode sumber diputar lewat streaming`() {
        assertEquals(Kind.STREAM, PlayDecision.kindOf("kisskh//ep/1", hasDownloadedFile = false))
    }

    @Test fun `id yang bentuknya salah ditolak`() {
        assertEquals(Kind.INVALID, PlayDecision.kindOf("tanpa-pemisah", hasDownloadedFile = false))
        assertEquals(Kind.INVALID, PlayDecision.kindOf("kisskh/", hasDownloadedFile = false))
    }

    @Test fun `nama episode memakai judul atau nomor`() {
        assertEquals("Pertemuan", PlayDecision.episodeName("Pertemuan", 3f))
        assertEquals("Episode 3", PlayDecision.episodeName(null, 3f))
        assertEquals("Episode 5.5", PlayDecision.episodeName("  ", 5.5f))
    }

    @Test fun `kunci catatan tonton episode pustaka sama untuk semua cara memutar`() {
        assertEquals("ep:kisskh//drama/1/ep/2", PlayDecision.progressKey("kisskh//drama/1/ep/2"))
        assertEquals("ep:local/content://x/y", PlayDecision.progressKey("local/content://x/y"))
    }

    @Test fun `kunci file tanpa episode berdasar path dan tidak bentrok dengan kunci pustaka`() {
        val key = PlayDecision.fileProgressKey("/sdcard/Yomi/a.mkv")
        assertEquals("file:/sdcard/Yomi/a.mkv", key)
        assertFalse(key.startsWith("ep:"))
    }
}
