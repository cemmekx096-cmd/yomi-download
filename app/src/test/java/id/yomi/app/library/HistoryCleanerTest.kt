// app/src/test/java/id/yomi/app/library/HistoryCleanerTest.kt
package id.yomi.app.library

import id.yomi.app.player.InMemoryWatchStore
import id.yomi.app.player.WatchProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryCleanerTest {

    private class FakePort(val episodes: Map<String, List<String>>) : HistoryPort {
        val calls = ArrayList<String>()
        override suspend fun historyEpisodeIds(seriesIds: Set<String>?): List<String> {
            calls.add("ids:${seriesIds?.sorted()}")
            return episodes.filterKeys { seriesIds == null || it in seriesIds }.values.flatten()
        }

        override suspend fun resetHistory(seriesIds: Set<String>?) {
            calls.add("reset:${seriesIds?.sorted()}")
        }
    }

    private val p = WatchProgress(1000, 5000, 7)

    private fun store(vararg ids: String) = InMemoryWatchStore().also { s -> ids.forEach { s.put("ep:$it", p) } }

    @Test fun removeSeriesResetsThenDropsLegacyRecordsOfThoseEpisodes() = runBlocking {
        val port = FakePort(mapOf("a" to listOf("k/1", "k/2"), "b" to listOf("k/9")))
        val legacy = store("k/1", "k/2", "k/9")
        val n = HistoryCleaner(port, legacy).removeSeries(setOf("a"))
        assertEquals(2, n)
        assertNull(legacy.get("ep:k/1"))
        assertNull(legacy.get("ep:k/2"))
        assertNotNull(legacy.get("ep:k/9"))
    }

    @Test fun idsAreReadBeforeTheResetBecauseResetErasesTheEvidence() = runBlocking {
        val port = FakePort(mapOf("a" to listOf("k/1")))
        HistoryCleaner(port, store("k/1")).removeSeries(setOf("a"))
        assertEquals(listOf("ids:[a]", "reset:[a]"), port.calls)
    }

    @Test fun clearAllCoversEveryEpisode() = runBlocking {
        val port = FakePort(mapOf("a" to listOf("k/1"), "b" to listOf("k/9")))
        val legacy = store("k/1", "k/9")
        assertEquals(2, HistoryCleaner(port, legacy).clearAll())
        assertEquals(listOf("ids:null", "reset:null"), port.calls)
        assertNull(legacy.get("ep:k/1"))
        assertNull(legacy.get("ep:k/9"))
    }

    @Test fun emptySelectionDoesNothing() = runBlocking {
        val port = FakePort(mapOf("a" to listOf("k/1")))
        val legacy = store("k/1")
        assertEquals(0, HistoryCleaner(port, legacy).removeSeries(emptySet()))
        assertEquals(emptyList<String>(), port.calls)
        assertNotNull(legacy.get("ep:k/1"))
    }

    @Test fun otherLegacyKeysAreUntouched() = runBlocking {
        val port = FakePort(mapOf("a" to listOf("k/1")))
        val legacy = store("k/1")
        legacy.put("file:/sdcard/x.mkv", p)
        HistoryCleaner(port, legacy).clearAll()
        assertNotNull(legacy.get("file:/sdcard/x.mkv"))
    }

    @Test fun nothingToCleanReturnsZero() = runBlocking {
        assertEquals(0, HistoryCleaner(FakePort(emptyMap()), InMemoryWatchStore()).clearAll())
    }

    @Test fun prefixMatchesTheKeyUsedByThePlayer() {
        assertEquals("ep:", HistoryCleaner.WATCH_KEY_PREFIX)
    }
}
