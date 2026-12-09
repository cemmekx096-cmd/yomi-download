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

    @Test fun `sweep membuang yang lama dan menyisakan yang baru`() {
        val st = File(dir, "st").also { it.mkdirs() }
        val old = File(st, "old.srt").also { it.writeText("x"); it.setLastModified(1_000L) }
        val fresh = File(st, "fresh.srt").also { it.writeText("x"); it.setLastModified(9_500L) }
        val removed = LocalTrackFiles.sweep(st, nowMs = 10_000L, maxAgeMs = 5_000L)
        assertEquals(1, removed)
        assertTrue(!old.exists())
        assertTrue(fresh.exists())
    }

    @Test fun `sweep tepat di batas tidak membuang dan folder hilang aman`() {
        val st = File(dir, "st2").also { it.mkdirs() }
        val edge = File(st, "edge.srt").also { it.writeText("x"); it.setLastModified(5_000L) }
        assertEquals(0, LocalTrackFiles.sweep(st, nowMs = 10_000L, maxAgeMs = 5_000L))
        assertTrue(edge.exists())
        assertEquals(0, LocalTrackFiles.sweep(File(dir, "tidak-ada"), 10_000L, 5_000L))
    }

    @Test fun `sweep tidak menyentuh subfolder`() {
        val st = File(dir, "st3").also { it.mkdirs() }
        val sub = File(st, "sub").also { it.mkdirs(); it.setLastModified(1L) }
        assertEquals(0, LocalTrackFiles.sweep(st, nowMs = 10_000L, maxAgeMs = 5L))
        assertTrue(sub.exists())
    }
}
