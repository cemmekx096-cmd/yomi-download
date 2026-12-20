// app/src/test/java/id/yomi/app/local/LocalSyncTest.kt
package id.yomi.app.local

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.db.entity.LibrarySeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class LocalSyncTest {
    private fun data(vararg ids: String, title: String = "A") = LocalSeriesData(
        "local:$title", title, "cov",
        ids.mapIndexed { i, id -> LocalEpisodeData("local/$id", id, "Ep ${i + 1}", (i + 1).toFloat(), i, 5000L) },
    )

    private fun ep(id: String, watched: Boolean = false, pos: Long = 0, last: Long = 0, isNew: Boolean = true) =
        LibraryEpisodeEntity(
            episodeId = "local/$id", seriesId = "local:A", number = 99f, title = "lama", sortIndex = 9,
            watched = watched, positionMs = pos, lastWatchedAtMillis = last, firstSeenAtMillis = 111, isNew = isNew,
        )

    @Test fun newSeriesRowIsLocalAndNotFavorite() {
        val r = LocalSync.seriesRow(null, data("a", "b"), 1000)
        assertEquals("LOCAL", r.origin)
        assertEquals("local:A", r.seriesId)
        assertEquals("cov", r.coverUrl)
        assertEquals(2, r.totalEpisodes)
        assertEquals(1000L, r.addedAtMillis)
        assertEquals("A", r.folderName)
        assertFalse(r.isFavorite)
    }

    @Test fun existingSeriesRowKeepsUserState() {
        val old = LibrarySeriesEntity(
            seriesId = "local:A", origin = "LOCAL", title = "A", isFavorite = true, favoriteAtMillis = 42,
            lastWatchedAtMillis = 77, addedAtMillis = 5,
        )
        val r = LocalSync.seriesRow(old, data("a"), 9000)
        assertTrue(r.isFavorite)
        assertEquals(42L, r.favoriteAtMillis)
        assertEquals(77L, r.lastWatchedAtMillis)
        assertEquals(5L, r.addedAtMillis)
        assertEquals(9000L, r.lastRefreshAtMillis)
    }

    @Test fun episodesKeepWatchStateAndFollowTheFiles() {
        val rows = LocalSync.episodeRows("local:A", listOf(ep("a", watched = true, pos = 0, last = 50)), data("a", "b"), 8000)
        val a = rows[0]
        assertTrue(a.watched)
        assertEquals(50L, a.lastWatchedAtMillis)
        assertEquals("Ep 1", a.title)
        assertEquals(1f, a.number, 0f)
        assertEquals(0, a.sortIndex)
        assertEquals(111L, a.firstSeenAtMillis)
        assertEquals(5000L, a.uploadedAtMillis)
        val b = rows[1]
        assertFalse(b.watched)
        assertEquals(8000L, b.firstSeenAtMillis)
    }

    @Test fun localEpisodesAreNeverNew() {
        val rows = LocalSync.episodeRows("local:A", listOf(ep("a", isNew = true)), data("a", "b"), 1)
        assertTrue(rows.none { it.isNew })
    }

    @Test fun zeroModifiedTimeBecomesNull() {
        val d = LocalSeriesData("local:A", "A", null, listOf(LocalEpisodeData("local/x", "x", "t", 1f, 0, 0L)))
        assertNull(LocalSync.episodeRows("local:A", emptyList(), d, 1).single().uploadedAtMillis)
    }

    @Test fun removedEpisodesAreThoseMissingFromTheScan() {
        val removed = LocalSync.removedEpisodeIds(listOf(ep("a"), ep("b"), ep("c")), data("a", "c"))
        assertEquals(listOf("local/b"), removed)
    }

    @Test fun staleSeriesAreThoseMissingFromTheScan() {
        val stale = LocalSync.staleSeriesIds(setOf("local:A", "local:B"), listOf(data("x", title = "A")))
        assertEquals(setOf("local:B"), stale)
    }

    @Test fun emptyScanNeverDeletesAnything() {
        assertTrue(LocalSync.staleSeriesIds(setOf("local:A", "local:B"), emptyList()).isEmpty())
    }
}
