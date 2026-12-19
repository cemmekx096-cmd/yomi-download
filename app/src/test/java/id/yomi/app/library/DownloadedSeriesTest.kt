// app/src/test/java/id/yomi/app/library/DownloadedSeriesTest.kt
package id.yomi.app.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadedSeriesTest {
    private fun row(id: String, title: String = "Judul", count: Int = 2, cover: String? = "c") =
        DownloadedSeriesInput(id, title, cover, count)

    @Test fun parseIdSplitsAtTheFirstSlash() {
        assertEquals("kisskh" to "/drama/12", DownloadedSeries.parseId("kisskh//drama/12"))
        assertEquals("otakudesu" to "anime/x/y", DownloadedSeries.parseId("otakudesu/anime/x/y"))
    }

    @Test fun parseIdRejectsMissingParts() {
        assertNull(DownloadedSeries.parseId("kisskh"))
        assertNull(DownloadedSeries.parseId("kisskh/"))
        assertNull(DownloadedSeries.parseId("/abc"))
        assertNull(DownloadedSeries.parseId(""))
    }

    @Test fun buildKeepsDatabaseOrderAndFields() {
        val out = DownloadedSeries.build(listOf(row("a/1", "Satu", 3), row("b/2", "Dua", 1, null)))
        assertEquals(listOf("Satu", "Dua"), out.map { it.title })
        assertEquals("a", out[0].sourceKey)
        assertEquals("1", out[0].ref)
        assertEquals("a/1", out[0].seriesId)
        assertEquals("c", out[0].coverUrl)
        assertNull(out[1].coverUrl)
    }

    @Test fun buildDropsEmptyAndBrokenRows() {
        val out = DownloadedSeries.build(listOf(row("a/1", count = 0), row("rusak"), row("b/2", count = -1), row("c/3")))
        assertEquals(listOf("c/3"), out.map { it.seriesId })
    }

    @Test fun blankTitleGetsPlaceholder() {
        assertEquals("Tanpa judul", DownloadedSeries.build(listOf(row("a/1", title = "  "))).single().title)
    }

    @Test fun countText() {
        assertEquals("1 episode", DownloadedSeries.build(listOf(row("a/1", count = 1))).single().countText)
        assertEquals("12 episode", DownloadedSeries.build(listOf(row("a/1", count = 12))).single().countText)
    }

    @Test fun emptyInput() {
        assertTrue(DownloadedSeries.build(emptyList()).isEmpty())
    }
}
