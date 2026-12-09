// app/src/test/java/id/yomi/app/download/tracks/LocalTrackFilesTest.kt
package id.yomi.app.download.tracks

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalTrackFilesTest {

    private lateinit var dir: File

    @Before fun setUp() {
        dir = createTempDir("localtrack")
    }

    @After fun tearDown() {
        dir.deleteRecursively()
    }

    private fun srt(name: String, text: String = "1\n00:00:01,000 --> 00:00:02,000\nHalo\n"): File =
        File(dir, name).also { it.writeText(text) }

    @Test fun `nama staging stabil dan beda per episode`() {
        val a = LocalTrackFiles.stagedName("kisskh/1/2", "srt")
        assertEquals(a, LocalTrackFiles.stagedName("kisskh/1/2", "srt"))
        assertNotEquals(a, LocalTrackFiles.stagedName("kisskh/1/3", "srt"))
        assertTrue(a.endsWith(".srt"))
    }

    @Test fun `link http dikembalikan apa adanya`() {
        assertEquals("https://a.b/x.srt", LocalTrackFiles.stage("https://a.b/x.srt", "e", "srt", File(dir, "st")))
    }

    @Test fun `file lokal disalin ke staging dan tetap ada walau sumber dihapus`() {
        val src = srt("kisskh_sub_9.srt")
        val staged = LocalTrackFiles.stage(LocalFileLink.urlOf(src.absolutePath), "kisskh/1/9", "srt", File(dir, "st"))!!
        src.delete()
        val copy = File(LocalFileLink.pathOf(staged)!!)
        assertTrue(copy.isFile)
        assertTrue(copy.readText().contains("Halo"))
        assertTrue(copy.absolutePath.startsWith(File(dir, "st").absolutePath))
    }

    @Test fun `sumber hilang menghasilkan null`() {
        assertNull(LocalTrackFiles.stage(LocalFileLink.urlOf(File(dir, "tidak-ada.srt").absolutePath), "e", "srt", File(dir, "st")))
    }

    @Test fun `copy menyalin dan menimpa target lama`() {
        val src = srt("a.srt", "baru")
        val target = File(dir, "out/x.srt").also { it.parentFile.mkdirs(); it.writeText("lama sekali panjang") }
        val r = LocalTrackFiles.copy(LocalFileLink.urlOf(src.absolutePath), target)
        assertEquals(LocalCopyResult.Copied(4), r)
        assertEquals("baru", target.readText())
    }

    @Test fun `copy dengan sumber hilang atau bukan link lokal`() {
        val target = File(dir, "o.srt")
        assertEquals(LocalCopyResult.Missing, LocalTrackFiles.copy(LocalFileLink.urlOf(File(dir, "x").absolutePath), target))
        assertEquals(LocalCopyResult.Missing, LocalTrackFiles.copy("https://a.b/x.srt", target))
        assertTrue(!target.exists())
    }
}
