// app/src/test/java/id/yomi/app/library/UpdateCheckerTest.kt
package id.yomi.app.library

import id.yomi.app.sources.HealthStatus
import id.yomi.app.sources.SourceHealthTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UpdateCheckerTest {

    private class Fake(
        val ids: List<String>,
        val available: Set<String> = setOf("a", "b"),
        val onFetch: suspend (seriesId: String, sourceKey: String, ref: String) -> Int = { _, _, _ -> 0 },
    ) : UpdateGateway {
        val calls = ArrayList<String>()
        override suspend fun favoriteSeriesIds(): List<String> = ids
        override fun isSourceAvailable(sourceKey: String): Boolean = sourceKey in available
        override suspend fun fetchAndSync(seriesId: String, sourceKey: String, ref: String): Int {
            synchronized(calls) { calls.add(seriesId) }
            return onFetch(seriesId, sourceKey, ref)
        }
    }

    private val health = SourceHealthTracker { 1L }

    @Test fun sumsNewEpisodesAndCountsChecked() = runBlocking {
        val g = Fake(listOf("a:/x", "a:/y", "b:/z")) { id, _, _ -> if (id == "b:/z") 2 else 1 }
        val r = UpdateChecker(g, health).runIfIdle()
        assertEquals(UpdateReport(checked = 3, newEpisodes = 4), r)
    }

    @Test fun noFavoritesGivesEmptyReport() = runBlocking {
        assertEquals(UpdateReport(), UpdateChecker(Fake(emptyList()), health).runIfIdle())
    }

    @Test fun unknownOrDisabledSourceAndBrokenIdsAreSkipped() = runBlocking {
        val g = Fake(listOf("a:/x", "off:/y", "broken", ":/z", "a:"))
        val r = UpdateChecker(g, health).runIfIdle()
        assertEquals(UpdateReport(checked = 1, skipped = 4), r)
        assertEquals(listOf("a:/x"), g.calls)
    }

    @Test fun oneFailureDoesNotStopOthersAndIsRecordedInHealth() = runBlocking {
        val g = Fake(listOf("a:/x", "a:/y", "a:/z")) { id, _, _ ->
            if (id == "a:/y") throw IllegalStateException("situs rusak") else 1
        }
        val r = UpdateChecker(g, health).runIfIdle()
        assertEquals(UpdateReport(checked = 2, newEpisodes = 2, failed = 1), r)
        val h = health.get("a")
        assertEquals(1, h.failures)
        assertEquals(2, h.successes)
        assertEquals(0, h.consecutiveFailures)
        assertTrue(h.lastError!!.contains("situs rusak"))
    }

    @Test fun sourceIsAbandonedAfterConsecutiveFailures() = runBlocking {
        val ids = (1..6).map { "a:/e$it" } + "b:/ok"
        val g = Fake(ids) { _, key, _ -> if (key == "a") error("mati") else 3 }
        val r = UpdateChecker(g, health, maxConsecutiveFailures = 3).runIfIdle()
        assertEquals(UpdateReport(checked = 1, newEpisodes = 3, failed = 3, skipped = 3), r)
        assertEquals(3, g.calls.count { it.startsWith("a:") })
        assertEquals(HealthStatus.BROKEN, health.get("a").status)
        assertEquals(HealthStatus.HEALTHY, health.get("b").status)
    }

    @Test fun successResetsTheFailureStreak() = runBlocking {
        val fail = setOf("a:/e1", "a:/e2", "a:/e4", "a:/e5")
        val g = Fake((1..6).map { "a:/e$it" }) { id, _, _ -> if (id in fail) error("x") else 0 }
        val r = UpdateChecker(g, health, maxConsecutiveFailures = 3).runIfIdle()
        assertEquals(UpdateReport(checked = 2, failed = 4), r)
        assertEquals(6, g.calls.size)
    }

    @Test fun twoFailuresAreStillBelowTheDefaultLimit() = runBlocking {
        val g = Fake(listOf("a:/1", "a:/2", "a:/3")) { id, _, _ -> if (id == "a:/3") 1 else error("x") }
        val r = UpdateChecker(g, health).runIfIdle()
        assertEquals(UpdateReport(checked = 1, newEpisodes = 1, failed = 2), r)
    }

    @Test fun sameSourceIsCheckedInOrder() = runBlocking {
        val g = Fake(listOf("a:/1", "a:/2", "a:/3"))
        UpdateChecker(g, health).runIfIdle()
        assertEquals(listOf("a:/1", "a:/2", "a:/3"), g.calls)
    }

    @Test fun differentSourcesRunAtTheSameTime() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val g = Fake(listOf("a:/1", "b:/1")) { _, key, _ ->
            if (key == "a") gate.await() else gate.complete(Unit)
            1
        }
        // Bila sumber diperiksa bergantian (bukan bersamaan), sumber a menunggu selamanya.
        val r = withTimeout(3000) { UpdateChecker(g, health).runIfIdle() }
        assertEquals(UpdateReport(checked = 2, newEpisodes = 2), r)
    }

    @Test fun secondRunWhileBusyReturnsNull() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val g = Fake(listOf("a:/1")) { _, _, _ ->
            started.complete(Unit)
            release.await()
            1
        }
        val checker = UpdateChecker(g, health)
        val first = async { checker.runIfIdle() }
        started.await()
        assertNull(checker.runIfIdle())
        release.complete(Unit)
        assertEquals(1, first.await()!!.newEpisodes)
        assertNotNull(checker.runIfIdle())
    }

    @Test fun lockIsReleasedAfterAnError() = runBlocking {
        var broken = true
        val g = object : UpdateGateway {
            override suspend fun favoriteSeriesIds(): List<String> {
                if (broken) throw IllegalStateException("db")
                return emptyList()
            }
            override fun isSourceAvailable(sourceKey: String) = true
            override suspend fun fetchAndSync(seriesId: String, sourceKey: String, ref: String) = 0
        }
        val checker = UpdateChecker(g, health)
        try {
            checker.runIfIdle()
            fail("harus melempar")
        } catch (e: IllegalStateException) {
            assertEquals("db", e.message)
        }
        broken = false
        assertEquals(UpdateReport(), checker.runIfIdle())
    }

    @Test fun cancellationIsNotCountedAsFailure() = runBlocking {
        val g = Fake(listOf("a:/1")) { _, _, _ -> throw CancellationException("batal") }
        try {
            UpdateChecker(g, health).runIfIdle()
            fail("harus melempar")
        } catch (e: CancellationException) {
            // diharapkan
        }
        assertEquals(0, health.get("a").failures)
    }
}
