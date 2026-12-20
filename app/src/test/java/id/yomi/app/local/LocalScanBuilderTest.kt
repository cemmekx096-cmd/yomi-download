// app/src/test/java/id/yomi/app/local/LocalScanBuilderTest.kt
package id.yomi.app.local

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class LocalScanBuilderTest {
    private fun f(name: String, uri: String = "u/$name", mod: Long = 0) = ScannedFile(name, uri, mod)

    @Test fun eachFolderWithVideosBecomesASeries() {
        val out = LocalScanBuilder.build(
            listOf(
                ScannedFolder("Bleach", listOf(f("Bleach 2.mkv"), f("Bleach 10.mkv"), f("Bleach 1.mkv"))),
                ScannedFolder("Kosong", listOf(f("catatan.txt"))),
            ),
        )
        assertEquals(1, out.size)
        val s = out.single()
        assertEquals("local:Bleach", s.seriesId)
        assertEquals("Bleach", s.title)
        assertEquals(listOf("Bleach 1", "Bleach 2", "Bleach 10"), s.episodes.map { it.title })
        assertEquals(listOf(1f, 2f, 10f), s.episodes.map { it.number })
        assertEquals(listOf(0, 1, 2), s.episodes.map { it.sortIndex })
        assertEquals("local/u/Bleach 1.mkv", s.episodes[0].episodeId)
    }

    @Test fun seriesAreSortedByNaturalName() {
        val v = listOf(f("a.mkv"))
        val out = LocalScanBuilder.build(listOf(ScannedFolder("S10", v), ScannedFolder("S2", v), ScannedFolder("s1", v)))
        assertEquals(listOf("s1", "S2", "S10"), out.map { it.title })
    }

    @Test fun hiddenFoldersAndFilesAreSkipped() {
        val out = LocalScanBuilder.build(
            listOf(
                ScannedFolder(".thumbnails", listOf(f("a.mkv"))),
                ScannedFolder("Ok", listOf(f(".hidden.mkv"), f("b.mkv"))),
                ScannedFolder("  ", listOf(f("c.mkv"))),
            ),
        )
        assertEquals(listOf("Ok"), out.map { it.title })
        assertEquals(1, out.single().episodes.size)
    }

    @Test fun coverIsPickedByRankAndMissingIsNull() {
        val withCover = LocalScanBuilder.build(
            listOf(ScannedFolder("A", listOf(f("poster.jpg"), f("cover.png"), f("x.mkv")))),
        ).single()
        assertEquals("u/cover.png", withCover.coverUri)
        val without = LocalScanBuilder.build(listOf(ScannedFolder("B", listOf(f("x.mkv"))))).single()
        assertNull(without.coverUri)
    }

    @Test fun numberFallsBackToPositionWhenNameHasNoDigits() {
        val s = LocalScanBuilder.build(listOf(ScannedFolder("A", listOf(f("Awal.mkv"), f("Tengah.mkv"))))).single()
        assertEquals(listOf(1f, 2f), s.episodes.map { it.number })
    }

    @Test fun modifiedTimeIsCarried() {
        val s = LocalScanBuilder.build(listOf(ScannedFolder("A", listOf(f("1.mkv", mod = 777))))).single()
        assertEquals(777L, s.episodes.single().modifiedAtMillis)
    }

    @Test fun emptyInput() {
        assertTrue(LocalScanBuilder.build(emptyList()).isEmpty())
    }
}
