// app/src/test/java/id/yomi/app/library/LibraryMappersTest.kt
package id.yomi.app.library

import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesInfo
import id.yomi.app.contract.SeriesOrigin
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId
import id.yomi.app.library.db.entity.EpisodeCountRow
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryMappersTest {
    private val info = SeriesInfo(
        id = SeriesId("kisskh:1"), sourceId = SourceId("kisskh"), title = "Judul Baru", coverUrl = "https://c/1.jpg",
        description = "Sinopsis", genres = listOf("Drama", "Romance"), status = SeriesStatus.ONGOING,
        languageTag = "id", languageLabel = "Indonesia", totalEpisodes = 12,
    )

    private fun entity(fav: Boolean = true) = LibrarySeriesEntity(
        seriesId = "kisskh:1", origin = "SOURCE", sourceId = "kisskh", sourceName = "KissKH", title = "Judul Lama",
        coverUrl = "https://c/lama.jpg", description = "Lama", genres = "Action", status = "COMPLETED",
        totalEpisodes = 10, isFavorite = fav, favoriteAtMillis = 777, folderName = "Judul", lastWatchedAtMillis = 555,
        addedAtMillis = 100, lastRefreshAtMillis = 200,
    )

    @Test fun mergeCreatesNewSeriesNotFavorite() {
        val e = LibraryMappers.mergeFromSource(null, info, "KissKH", 5000)
        assertEquals("kisskh:1", e.seriesId)
        assertEquals("SOURCE", e.origin)
        assertEquals("KissKH", e.sourceName)
        assertEquals("Drama\nRomance", e.genres)
        assertEquals("ONGOING", e.status)
        assertEquals(12, e.totalEpisodes)
        assertEquals(5000, e.addedAtMillis)
        assertEquals(5000, e.lastRefreshAtMillis)
        assertFalse(e.isFavorite)
    }

    @Test fun mergeKeepsUserFieldsAndUpdatesSourceFields() {
        val e = LibraryMappers.mergeFromSource(entity(), info, "KissKH", 9000)
        assertTrue(e.isFavorite)
        assertEquals(777, e.favoriteAtMillis)
        assertEquals(555, e.lastWatchedAtMillis)
        assertEquals(100, e.addedAtMillis)
        assertEquals("Judul", e.folderName)
        assertEquals("Judul Baru", e.title)
        assertEquals("Sinopsis", e.description)
        assertEquals("ONGOING", e.status)
        assertEquals(9000, e.lastRefreshAtMillis)
    }

    @Test fun mergeKeepsOldValuesWhenSourceHasNone() {
        val sparse = info.copy(coverUrl = null, description = null, genres = emptyList(), totalEpisodes = 0, languageTag = null)
        val e = LibraryMappers.mergeFromSource(entity(), sparse, null, 9000)
        assertEquals("https://c/lama.jpg", e.coverUrl)
        assertEquals("Lama", e.description)
        assertEquals("Action", e.genres)
        assertEquals(10, e.totalEpisodes)
        assertEquals("KissKH", e.sourceName)
    }

    @Test fun summaryUsesCountsForBadges() {
        val s = LibraryMappers.toSummary(entity(), EpisodeCountRow("kisskh:1", total = 3, watched = 2, newCount = 1), downloadedEpisodes = 2)
        assertEquals(66, s.badges.watchedPercent)
        assertEquals(1, s.badges.newEpisodeCount)
        assertEquals(2, s.badges.downloadedEpisodeCount)
        assertTrue(s.badges.isFavorite)
        assertEquals(SourceId("kisskh"), s.sourceId)
        assertEquals(listOf("Action"), s.genres)
        assertNull(s.subtitle)
    }

    @Test fun summaryWithoutCountsFallsBackToSavedTotal() {
        val s = LibraryMappers.toSummary(entity(), null)
        assertEquals(0, s.badges.watchedPercent)
        assertFalse(s.badges.isCompleted)
    }

    @Test fun summaryHidesNewBadgeWhenSettingOff() {
        val s = LibraryMappers.toSummary(entity(), EpisodeCountRow("kisskh:1", 3, 0, 2), showNewEpisodeBadge = false)
        assertEquals(0, s.badges.newEpisodeCount)
    }

    @Test fun unknownEnumNamesFallBackSafely() {
        assertEquals(SeriesOrigin.SOURCE, LibraryMappers.origin("???"))
        assertEquals(SeriesStatus.UNKNOWN, LibraryMappers.status("???"))
        assertEquals(SeriesOrigin.LOCAL, LibraryMappers.origin("LOCAL"))
        assertEquals(SeriesStatus.ON_HIATUS, LibraryMappers.status("ON_HIATUS"))
    }

    @Test fun toSeriesMapsAllFields() {
        val s = LibraryMappers.toSeries(entity())
        assertEquals("Judul Lama", s.title)
        assertEquals(SeriesStatus.COMPLETED, s.status)
        assertEquals("KissKH", s.sourceName)
        assertEquals("Judul", s.folderName)
        assertTrue(s.isFavorite)
        assertEquals(10, s.totalEpisodes)
    }
}
