// app/src/test/java/id/yomi/app/library/SourceSeriesMapperTest.kt
package id.yomi.app.library

import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesStatus
import id.yomi.app.contract.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceSeriesMapperTest {
    private val data = SourceAnimeData(
        url = "/Drama/1", title = "Judul", thumbnailUrl = "https://c/1.jpg",
        description = "  Sinopsis \n", genre = "Drama, Romance,, Drama ", status = 1,
    )

    @Test fun mapsAllFields() {
        val i = SourceSeriesMapper.toInfo("kisskh", data, 12)
        assertEquals(SeriesId("kisskh:/Drama/1"), i.id)
        assertEquals(SourceId("kisskh"), i.sourceId)
        assertEquals("Judul", i.title)
        assertEquals("https://c/1.jpg", i.coverUrl)
        assertEquals("Sinopsis", i.description)
        assertEquals(listOf("Drama", "Romance"), i.genres)
        assertEquals(SeriesStatus.ONGOING, i.status)
        assertEquals(12, i.totalEpisodes)
    }

    @Test fun blankFieldsBecomeNull() {
        val i = SourceSeriesMapper.toInfo("s", data.copy(thumbnailUrl = " ", description = "  ", genre = null), -3)
        assertNull(i.coverUrl)
        assertNull(i.description)
        assertEquals(emptyList<String>(), i.genres)
        assertEquals(0, i.totalEpisodes)
    }

    @Test fun statusCodes() {
        assertEquals(SeriesStatus.ONGOING, SourceSeriesMapper.statusOf(1))
        assertEquals(SeriesStatus.COMPLETED, SourceSeriesMapper.statusOf(2))
        assertEquals(SeriesStatus.COMPLETED, SourceSeriesMapper.statusOf(4))
        assertEquals(SeriesStatus.ON_HIATUS, SourceSeriesMapper.statusOf(6))
        assertEquals(SeriesStatus.UNKNOWN, SourceSeriesMapper.statusOf(0))
        assertEquals(SeriesStatus.UNKNOWN, SourceSeriesMapper.statusOf(3))
        assertEquals(SeriesStatus.UNKNOWN, SourceSeriesMapper.statusOf(5))
        assertEquals(SeriesStatus.UNKNOWN, SourceSeriesMapper.statusOf(99))
    }
}
