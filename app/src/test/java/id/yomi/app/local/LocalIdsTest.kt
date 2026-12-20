// app/src/test/java/id/yomi/app/local/LocalIdsTest.kt
package id.yomi.app.local

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class LocalIdsTest {
    @Test fun seriesIdFollowsSourceKeyColonRefShape() {
        assertEquals("local:Naruto", LocalIds.series("Naruto"))
        assertEquals("local" to "Naruto", id.yomi.app.library.SeriesIds.parse(LocalIds.series("Naruto")))
    }

    @Test fun isLocalSeries() {
        assertTrue(LocalIds.isLocalSeries("local:Naruto"))
        assertFalse(LocalIds.isLocalSeries("local:"))
        assertFalse(LocalIds.isLocalSeries("kisskh:/drama/1"))
        assertFalse(LocalIds.isLocalSeries("localx:a"))
    }

    @Test fun episodeIdRoundTripsTheUri() {
        val uri = "content://com.android.externalstorage.documents/tree/x/document/x%3AYomi%2Fep1.mkv"
        assertEquals("local/$uri", LocalIds.episode(uri))
        assertEquals(uri, LocalIds.uriOf(LocalIds.episode(uri)))
    }

    @Test fun uriOfRejectsNonLocalIds() {
        assertNull(LocalIds.uriOf("kisskh//drama/1"))
        assertNull(LocalIds.uriOf("local/"))
        assertNull(LocalIds.uriOf(""))
    }
}
