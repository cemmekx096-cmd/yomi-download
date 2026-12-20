// app/src/test/java/id/yomi/app/local/LocalScanTextTest.kt
package id.yomi.app.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalScanTextTest {
    @Test fun emptyScanExplainsWhy() {
        assertTrue(LocalScanText.summary(LocalSyncResult(0, 0, 0)).startsWith("Tidak ada anime ditemukan"))
    }

    @Test fun summaryCountsSeriesAndEpisodes() {
        assertEquals("3 anime, 41 episode", LocalScanText.summary(LocalSyncResult(3, 41, 0)))
    }

    @Test fun removedSeriesAreMentioned() {
        assertEquals(
            "2 anime, 5 episode. 1 anime dihapus karena foldernya sudah tidak ada.",
            LocalScanText.summary(LocalSyncResult(2, 5, 1)),
        )
    }
}
