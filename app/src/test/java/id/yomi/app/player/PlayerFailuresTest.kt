// app/src/test/java/id/yomi/app/player/PlayerFailuresTest.kt
package id.yomi.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerFailuresTest {

    @Test fun `status HTTP digolongkan`() {
        assertNull(PlayerFailures.kindOfHttp(200))
        assertNull(PlayerFailures.kindOfHttp(206))
        assertNull(PlayerFailures.kindOfHttp(302))
        assertEquals(FailureKind.HTTP_REJECTED, PlayerFailures.kindOfHttp(401))
        assertEquals(FailureKind.HTTP_REJECTED, PlayerFailures.kindOfHttp(403))
        assertEquals(FailureKind.HTTP_REJECTED, PlayerFailures.kindOfHttp(410))
        assertEquals(FailureKind.HTTP_NOT_FOUND, PlayerFailures.kindOfHttp(404))
        assertEquals(FailureKind.HTTP_OTHER, PlayerFailures.kindOfHttp(429))
        assertEquals(FailureKind.HTTP_OTHER, PlayerFailures.kindOfHttp(503))
    }

    @Test fun `link ditolak boleh dicoba lagi dan menyebut status`() {
        val e = PlayerFailures.describe(FailureKind.HTTP_REJECTED, httpStatus = 403)
        assertTrue(e.canRetry)
        assertTrue(e.message.contains("HTTP 403"))
        assertTrue(e.message.contains("kedaluwarsa"))
    }

    @Test fun `tidak ditemukan tidak bisa dicoba lagi`() {
        assertFalse(PlayerFailures.describe(FailureKind.HTTP_NOT_FOUND, httpStatus = 404).canRetry)
    }

    @Test fun `file lokal hilang punya pesan khusus`() {
        val local = PlayerFailures.describe(FailureKind.FILE_MISSING, isLocal = true)
        assertTrue(local.message.contains("dihapus"))
        assertFalse(local.canRetry)
        val remote = PlayerFailures.describe(FailureKind.FILE_MISSING, httpStatus = 404, isLocal = false)
        assertFalse(remote.message.contains("dihapus"))
    }

    @Test fun `masalah jaringan boleh dicoba lagi`() {
        assertTrue(PlayerFailures.describe(FailureKind.NO_NETWORK).canRetry)
        assertTrue(PlayerFailures.describe(FailureKind.TIMEOUT).canRetry)
        assertTrue(PlayerFailures.describe(FailureKind.HTTP_OTHER, httpStatus = 503).canRetry)
    }

    @Test fun `format dan dekoder tidak bisa dicoba lagi`() {
        assertFalse(PlayerFailures.describe(FailureKind.UNSUPPORTED_FORMAT).canRetry)
        assertFalse(PlayerFailures.describe(FailureKind.DECODER).canRetry)
    }

    @Test fun `tanpa status tidak ada tanda kurung kosong`() {
        assertFalse(PlayerFailures.describe(FailureKind.HTTP_REJECTED).message.contains("HTTP"))
    }

    @Test fun `semua golongan punya pesan tidak kosong`() {
        for (k in FailureKind.values()) assertTrue("$k", PlayerFailures.describe(k).message.isNotBlank())
    }
}
