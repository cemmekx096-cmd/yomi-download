// app/src/test/java/id/yomi/app/player/IncognitoWatchStoreTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncognitoWatchStoreTest {
    private val p = WatchProgress(1000, 5000, 7)

    @Test fun normalModeWritesAndRemoves() {
        val inner = InMemoryWatchStore()
        val s = IncognitoWatchStore(inner) { false }
        s.put("a", p)
        assertEquals(p, inner.get("a"))
        s.remove("a")
        assertNull(inner.get("a"))
    }

    @Test fun incognitoSkipsWrites() {
        val inner = InMemoryWatchStore()
        val s = IncognitoWatchStore(inner) { true }
        s.put("a", p)
        assertNull(inner.get("a"))
    }

    @Test fun incognitoKeepsExistingRecordOnRemove() {
        val inner = InMemoryWatchStore()
        inner.put("a", p)
        IncognitoWatchStore(inner) { true }.remove("a")
        assertEquals(p, inner.get("a"))
    }

    @Test fun readingStillWorksInIncognito() {
        val inner = InMemoryWatchStore()
        inner.put("a", p)
        assertEquals(p, IncognitoWatchStore(inner) { true }.get("a"))
    }

    @Test fun flagIsReadAtEveryCall() {
        val inner = InMemoryWatchStore()
        var on = true
        val s = IncognitoWatchStore(inner) { on }
        s.put("a", p)
        on = false
        s.put("b", p)
        assertNull(inner.get("a"))
        assertEquals(p, inner.get("b"))
    }
}
