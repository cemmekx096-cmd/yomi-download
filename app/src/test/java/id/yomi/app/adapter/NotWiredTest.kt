// app/src/test/java/id/yomi/app/adapter/NotWiredTest.kt
package id.yomi.app.adapter

import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class NotWiredTest {
    @Test fun downloadQueueIsEmptyAndObservable() = runBlocking {
        assertTrue(NotWiredDownloads().observeQueue().first().isEmpty())
        assertTrue(NotWiredDownloads().observeCompleted().first().isEmpty())
    }

    @Test fun actionsSayWhatIsNotWired() = runBlocking {
        try {
            NotWiredDownloads().cancelAllForSeries(SeriesId("a:1"))
            fail("harus dilempar")
        } catch (e: NotWiredException) {
            assertTrue(e.message!!.contains("downloads.cancelAllForSeries"))
        }
    }

    @Test fun sourcesThrowNotWired() = runBlocking {
        try {
            NotWiredSources().resolveMedia(EpisodeId("a/1"))
            fail("harus dilempar")
        } catch (e: NotWiredException) {
            assertTrue(e is UnsupportedOperationException)
        }
    }

    @Test fun storageRootIsNullAndBackupHasNoAutoBackup() = runBlocking {
        assertNull(NotWiredStorage().rootUri.first())
        assertNull(NotWiredBackup().lastAutoBackup())
    }

    @Test fun releasingTheStubPlayerIsSafe() {
        NotWiredPlayer().release()
        assertEquals(1, 1)
    }
}
