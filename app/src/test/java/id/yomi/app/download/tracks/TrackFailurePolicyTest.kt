// app/src/test/java/id/yomi/app/download/tracks/TrackFailurePolicyTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFailurePolicyTest {
    private val problems = listOf(
        ErrorKind.NOT_FOUND, ErrorKind.LINK_EXPIRED, ErrorKind.CLIENT_ERROR, ErrorKind.SERVER_ERROR,
        ErrorKind.NETWORK, ErrorKind.TIMEOUT, ErrorKind.RATE_LIMITED, ErrorKind.UNKNOWN,
    )

    @Test fun `audio dan subtitle bermasalah menanyakan pengguna`() {
        for (track in listOf(TrackKind.AUDIO, TrackKind.SUBTITLE)) {
            for (kind in problems) {
                assertEquals("$track $kind", TrackOutcome.ASK_USER, TrackFailurePolicy.decide(track, kind))
            }
        }
    }

    @Test fun `video gagal menggagalkan tugas`() {
        for (kind in problems) {
            assertEquals("$kind", TrackOutcome.FAIL_TASK, TrackFailurePolicy.decide(TrackKind.VIDEO, kind))
        }
    }

    @Test fun `ruang habis menjeda tugas untuk semua jenis track`() {
        for (track in TrackKind.entries) {
            assertEquals(TrackOutcome.PAUSE_TASK, TrackFailurePolicy.decide(track, ErrorKind.DISK_FULL))
        }
    }

    @Test fun `pembatalan tidak pernah ditanyakan`() {
        for (track in TrackKind.entries) {
            assertEquals(TrackOutcome.FAIL_TASK, TrackFailurePolicy.decide(track, ErrorKind.CANCELLED))
        }
    }

    @Test fun `pertanyaan menyebut jenis sebab dan menawarkan lanjut`() {
        val notFound = TrackFailurePolicy.askText(TrackKind.AUDIO, DownloadError(ErrorKind.NOT_FOUND, "x", 404))
        assertEquals("Audio gagal diunduh: link mati (HTTP 404). Lanjutkan tanpa audio?", notFound)

        val expired = TrackFailurePolicy.askText(TrackKind.SUBTITLE, DownloadError(ErrorKind.LINK_EXPIRED, "x", 403))
        assertEquals("Subtitle gagal diunduh: link kedaluwarsa atau ditolak server (HTTP 403). Lanjutkan tanpa subtitle?", expired)

        val expiredNoCode = TrackFailurePolicy.askText(TrackKind.AUDIO, DownloadError(ErrorKind.LINK_EXPIRED, "x"))
        assertFalse(expiredNoCode, expiredNoCode.contains("HTTP"))

        for (e in listOf(ErrorKind.TIMEOUT, ErrorKind.NETWORK)) {
            assertTrue(TrackFailurePolicy.askText(TrackKind.AUDIO, DownloadError(e, "x")).contains("koneksi gagal"))
        }
        val other = TrackFailurePolicy.askText(TrackKind.AUDIO, DownloadError(ErrorKind.SERVER_ERROR, "Server error 500"))
        assertTrue(other, other.contains("Server error 500"))
    }

    @Test fun `teks dilewati menyebut jenis`() {
        assertEquals("Audio dilewati atas pilihanmu.", TrackFailurePolicy.skippedText(TrackKind.AUDIO))
        assertEquals("Subtitle dilewati atas pilihanmu.", TrackFailurePolicy.skippedText(TrackKind.SUBTITLE))
    }

    @Test fun `teks gagal menyebut jenis track`() {
        assertEquals("Gagal mengunduh audio: link mati", TrackFailurePolicy.failureText(TrackKind.AUDIO, DownloadError(ErrorKind.NOT_FOUND, "link mati")))
        assertTrue(TrackFailurePolicy.failureText(TrackKind.VIDEO, DownloadError(ErrorKind.NETWORK, "putus")).startsWith("Gagal mengunduh video"))
    }
}
