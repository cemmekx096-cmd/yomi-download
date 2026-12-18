// app/src/test/java/id/yomi/app/library/EpisodeSyncTest.kt
package id.yomi.app.library

import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.player.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeSyncTest {
    private fun src(url: String, name: String = "Episode 1", number: Float = -1f, up: Long = 0) =
        SourceEpisodeData(url, name, number, up)

    private fun merge(
        existing: List<LibraryEpisodeEntity> = emptyList(),
        fetched: List<SourceEpisodeData>,
        now: Long = 1000,
        legacy: (String) -> WatchProgress? = { null },
    ) = EpisodeSync.merge("k:a", "k", existing, fetched, now, legacy)

    private fun old(url: String, f: LibraryEpisodeEntity.() -> LibraryEpisodeEntity = { this }) =
        LibraryEpisodeEntity(
            episodeId = "k/$url", seriesId = "k:a", number = 1f, firstSeenAtMillis = 5, sortIndex = 0,
        ).f()

    @Test fun idsUseSourceKeySlashUrl() {
        assertEquals("k//anime/x/ep1", EpisodeSync.episodeId("k", "/anime/x/ep1"))
        assertEquals("k//a/e1", merge(fetched = listOf(src("/a/e1"))).single().episodeId)
    }

    @Test fun firstSyncCreatesRowsThatAreNotNew() {
        val rows = merge(fetched = listOf(src("a", "Episode 1"), src("b", "Episode 2")))
        assertEquals(2, rows.size)
        assertTrue(rows.none { it.isNew })
        assertEquals(listOf(1f, 2f), rows.map { it.number })
        assertEquals(listOf(0, 1), rows.map { it.sortIndex })
        assertTrue(rows.all { it.firstSeenAtMillis == 1000L && it.seriesId == "k:a" })
    }

    @Test fun laterSyncMarksOnlyNewEpisodesAsNew() {
        val rows = merge(existing = listOf(old("a")), fetched = listOf(src("a"), src("b", "Episode 2")))
        assertFalse(rows.first { it.episodeId == "k/a" }.isNew)
        assertTrue(rows.first { it.episodeId == "k/b" }.isNew)
    }

    @Test fun existingUserStateIsKept() {
        val e = old("a") { copy(watched = true, bookmarked = true, positionMs = 42, durationMs = 99, lastWatchedAtMillis = 7, isNew = true) }
        val r = merge(existing = listOf(e), fetched = listOf(src("a", "Judul Baru", 5f, 111))).single()
        assertTrue(r.watched && r.bookmarked && r.isNew)
        assertEquals(42L, r.positionMs)
        assertEquals(99L, r.durationMs)
        assertEquals(7L, r.lastWatchedAtMillis)
        assertEquals(5L, r.firstSeenAtMillis)
        assertEquals("Judul Baru", r.title)
        assertEquals(5f, r.number, 0f)
        assertEquals(111L, r.uploadedAtMillis)
    }

    @Test fun unknownUploadTimeKeepsOldValue() {
        val e = old("a") { copy(uploadedAtMillis = 555) }
        assertEquals(555L, merge(existing = listOf(e), fetched = listOf(src("a", up = 0))).single().uploadedAtMillis)
    }

    @Test fun sortIndexFollowsSourceOrder() {
        val rows = merge(existing = listOf(old("a")), fetched = listOf(src("b"), src("a")))
        assertEquals(0, rows.first { it.episodeId == "k/b" }.sortIndex)
        assertEquals(1, rows.first { it.episodeId == "k/a" }.sortIndex)
    }

    @Test fun duplicateUrlsFromSourceAreCollapsed() {
        assertEquals(1, merge(fetched = listOf(src("a"), src("a", "Lain"))).size)
    }

    @Test fun blankNameBecomesNullTitle() {
        assertNull(merge(fetched = listOf(src("a", "  "))).single().title)
    }

    @Test fun episodesMissingFromSourceAreNotReturned() {
        val rows = merge(existing = listOf(old("a"), old("gone")), fetched = listOf(src("a")))
        assertEquals(listOf("k/a"), rows.map { it.episodeId })
    }

    @Test fun legacyProgressSeedsUnwatchedRows() {
        val legacy: (String) -> WatchProgress? = { id -> if (id == "k/a") WatchProgress(60_000, 1_400_000, 321, false) else null }
        val rows = merge(fetched = listOf(src("a"), src("b", "Episode 2")), legacy = legacy)
        val a = rows.first { it.episodeId == "k/a" }
        assertEquals(60_000L, a.positionMs)
        assertEquals(321L, a.lastWatchedAtMillis)
        assertEquals(0L, rows.first { it.episodeId == "k/b" }.positionMs)
    }

    @Test fun legacyWatchedMarksWatched() {
        val rows = merge(fetched = listOf(src("a")), legacy = { WatchProgress(0, 1_000_000, 9, true) })
        assertTrue(rows.single().watched)
    }

    @Test fun legacyNeverOverridesExistingLibraryProgress() {
        val e = old("a") { copy(lastWatchedAtMillis = 50, positionMs = 11) }
        val r = merge(existing = listOf(e), fetched = listOf(src("a")), legacy = { WatchProgress(99_000, 1, 99, false) }).single()
        assertEquals(11L, r.positionMs)
        assertEquals(50L, r.lastWatchedAtMillis)
    }

    @Test fun legacyNeverOverridesWatchedRow() {
        val e = old("a") { copy(watched = true) }
        val r = merge(existing = listOf(e), fetched = listOf(src("a")), legacy = { WatchProgress(99_000, 1, 99, false) }).single()
        assertEquals(0L, r.positionMs)
    }

    @Test fun emptyFetchedGivesNothing() {
        assertTrue(merge(existing = listOf(old("a")), fetched = emptyList()).isEmpty())
    }

    @Test fun newCountCountsOnlyUnknownEpisodesFlaggedNew() {
        val existing = listOf(old("a"), old("b"))
        val merged = merge(existing = existing, fetched = listOf(src("a"), src("b"), src("c"), src("d")))
        assertEquals(2, EpisodeSync.newCount(existing, merged))
    }

    @Test fun newCountIsZeroOnFirstSyncAndWhenNothingChanged() {
        val first = merge(fetched = listOf(src("a"), src("b")))
        assertEquals(0, EpisodeSync.newCount(emptyList(), first))
        assertEquals(0, EpisodeSync.newCount(first, merge(existing = first, fetched = listOf(src("a"), src("b")))))
    }

    @Test fun newCountIgnoresRowsAlreadyFlaggedNewBefore() {
        val existing = listOf(old("a"), old("b") { copy(isNew = true) })
        val merged = merge(existing = existing, fetched = listOf(src("a"), src("b")))
        assertEquals(0, EpisodeSync.newCount(existing, merged))
    }
}
