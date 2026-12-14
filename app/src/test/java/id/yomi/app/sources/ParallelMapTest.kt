// app/src/test/java/id/yomi/app/sources/ParallelMapTest.kt
package id.yomi.app.sources

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParallelMapTest {

    @Test fun keepsInputOrderEvenWhenLaterItemsFinishFirst() {
        val out = ParallelMap.mapBlocking(listOf(60L, 30L, 0L)) { d -> delay(d); d }
        assertEquals(listOf(60L, 30L, 0L), out)
    }

    @Test fun runsItemsConcurrentlyNotOneByOne() {
        val start = System.nanoTime()
        val out = ParallelMap.mapBlocking(listOf(1, 2, 3, 4)) { delay(400); it * 2 }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertEquals(listOf(2, 4, 6, 8), out)
        // Berurutan akan memakan >= 1600 ms; paralel kira-kira 400 ms.
        assertTrue("terlalu lambat: $elapsedMs ms", elapsedMs < 1200)
    }

    @Test fun emptyInputGivesEmptyList() {
        assertEquals(emptyList<Int>(), ParallelMap.mapBlocking(emptyList<Int>()) { it })
    }

    @Test fun mapNotNullDropsNullsKeepingOrder() {
        val out = ParallelMap.mapNotNullBlocking(listOf(1, 2, 3, 4)) { if (it % 2 == 0) it * 10 else null }
        assertEquals(listOf(20, 40), out)
    }

    @Test fun catchingFlatMapSkipsFailedItemsAndFlattensInOrder() {
        val out = ParallelMap.catchingFlatMapBlocking(listOf(1, 2, 3)) {
            if (it == 2) throw IllegalStateException("mirror mati") else listOf(it, it * 100)
        }
        assertEquals(listOf(1, 100, 3, 300), out)
    }

    @Test fun catchingFlatMapRethrowsCancellation() {
        try {
            ParallelMap.catchingFlatMapBlocking<Int, Int>(listOf(1)) { throw CancellationException("batal") }
            fail("harus dilempar")
        } catch (e: CancellationException) {
            // diharapkan
        }
    }

    @Test fun mapPropagatesFailure() {
        try {
            runBlocking { ParallelMap.map(listOf(1, 2)) { if (it == 2) throw IllegalArgumentException("x") else it } }
            fail("harus dilempar")
        } catch (e: IllegalArgumentException) {
            assertEquals("x", e.message)
        }
    }

    @Test fun catchingFlatMapAllFailuresGivesEmpty() {
        val out = ParallelMap.catchingFlatMapBlocking<Int, Int>(listOf(1, 2)) { throw RuntimeException("x") }
        assertEquals(emptyList<Int>(), out)
    }
}
