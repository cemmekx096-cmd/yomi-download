// app/src/test/java/id/yomi/app/adapter/LibraryMappingTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.LibraryQuery
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SourceId
import id.yomi.app.library.DownloadedSeriesItem
import id.yomi.app.library.HistoryItem
import id.yomi.app.library.UpdateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryMappingTest {
    private fun update(id: String = "kisskh:/drama/1", count: Int = 3) =
        UpdateItem(id, "Judul", "cover", count, 12f, 100L)

    @Test fun sourceIdComesFromTheKeyBeforeTheFirstColon() {
        assertEquals(SourceId("kisskh"), LibraryMapping.sourceIdOf("kisskh:/drama/1"))
        assertEquals(SourceId("otakudesu"), LibraryMapping.sourceIdOf("otakudesu:https://x.y/a:b"))
    }

    @Test fun localSeriesHaveNoSource() {
        assertNull(LibraryMapping.sourceIdOf("local:Naruto"))
    }

    @Test fun unknownIdHasNoSource() {
        assertNull(LibraryMapping.sourceIdOf("tanpa-titik-dua"))
        assertNull(LibraryMapping.sourceIdOf(""))
    }

    @Test fun updateCardCarriesNewEpisodeCountAndFavoriteFlag() {
        val s = LibraryMapping.updateSummary(update(count = 4))
        assertEquals(SeriesId("kisskh:/drama/1"), s.id)
        assertEquals("Judul", s.title)
        assertEquals("cover", s.coverUrl)
        assertEquals(4, s.badges.newEpisodeCount)
        assertTrue(s.badges.isFavorite)
        assertEquals(SourceId("kisskh"), s.sourceId)
    }

    @Test fun updateGroupsKeepDaysAndOrder() {
        val out = LibraryMapping.updateGroups(
            listOf(
                DatedGroup(2000L, listOf(update("a:1"), update("b:2"))),
                DatedGroup(1000L, listOf(update("c:3"))),
            ),
        )
        assertEquals(listOf(2000L, 1000L), out.map { it.dayStartMillis })
        assertEquals(listOf("a:1", "b:2"), out[0].items.map { it.id.value })
    }

    @Test fun historyCardShowsLastEpisodeAsSubtitle() {
        val h = HistoryItem("kisskh:/drama/1", "Judul", null, 7f, 5000L, false, 10L)
        assertEquals("Episode 7", LibraryMapping.historySummary(h).subtitle)
        val half = h.copy(episodeNumber = 7.5f)
        assertEquals("Episode 7.5", LibraryMapping.historySummary(half).subtitle)
        assertFalse(LibraryMapping.historySummary(h).badges.isFavorite)
    }

    @Test fun historyGroupsKeepDays() {
        val h = HistoryItem("a:1", "A", null, 1f, 0L, true, 5L)
        val out = LibraryMapping.historyGroups(listOf(DatedGroup(3000L, listOf(h))))
        assertEquals(3000L, out.single().dayStartMillis)
        assertEquals("A", out.single().items.single().title)
    }

    @Test fun downloadedCardUsesLibraryIdAndEpisodeCount() {
        val item = DownloadedSeriesItem("kisskh//drama/1", "kisskh", "/drama/1", "Judul", "c", 5)
        val s = LibraryMapping.downloadedSummary(item)
        assertEquals(SeriesId("kisskh:/drama/1"), s.id)
        assertEquals(SourceId("kisskh"), s.sourceId)
        assertEquals(5, s.badges.downloadedEpisodeCount)
    }

    @Test fun downloadedLocalHasNoSource() {
        val item = DownloadedSeriesItem("local/x", "local", "x", "Lokal", null, 1)
        assertNull(LibraryMapping.downloadedSummary(item).sourceId)
    }

    @Test fun downloadedListIsFilteredByTitle() {
        val items = listOf(
            DownloadedSeriesItem("a/1", "a", "1", "Naruto", null, 2),
            DownloadedSeriesItem("a/2", "a", "2", "Bleach", null, 3),
        )
        assertEquals(2, LibraryMapping.downloadedList(items, LibraryQuery()).size)
        assertEquals(listOf("Bleach"), LibraryMapping.downloadedList(items, LibraryQuery(text = "blea")).map { it.title })
        assertTrue(LibraryMapping.downloadedList(items, LibraryQuery(text = "zzz")).isEmpty())
    }

    @Test fun numberText() {
        assertEquals("12", LibraryMapping.numberText(12f))
        assertEquals("0", LibraryMapping.numberText(0f))
        assertEquals("12.5", LibraryMapping.numberText(12.5f))
    }
}
