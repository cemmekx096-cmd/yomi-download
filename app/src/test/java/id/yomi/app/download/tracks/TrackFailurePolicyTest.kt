// app/src/test/java/id/yomi/app/download/tracks/TrackFailurePolicyTest.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind
import id.yomi.app.download.retry.DownloadError
import id.yomi.app.download.retry.ErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFailurePolicyTest {

    @Test fun `link subtitle mati hanya peringatan`() {
        for (kind in listOf(ErrorKind.NOT_FOUND, ErrorKind.LINK_EXPIRED, ErrorKind.CLIENT_ERROR, ErrorKind.SERVER_ERROR, ErrorKind.NETWORK, ErrorKind.TIMEOUT, ErrorKind.RATE_LIMITED, ErrorKind.UNKNOWN)) {
            assertEquals("$kind", TrackOutcome.WARN_AND_CONTINUE, TrackFailurePolicy.decide(TrackKind.SUBTITLE, kind))
        }
    }

    @Test fun `video dan audio gagal menggagalkan tugas`() {
        for (track in listOf(TrackKind.VIDEO, TrackKind.AUDIO)) {
            for (kind in listOf(ErrorKind.NOT_FOUND, ErrorKind.LINK_EXPIRED, ErrorKind.NETWORK, ErrorKind.UNKNOWN)) {
                assertEquals("$track $kind", TrackOutcome.FAIL_TASK, TrackFailurePolicy.decide(track, kind))
            }
        }
    }

    @Test fun `ruang habis menjeda tugas untuk semua jenis track`() {
        for (track in TrackKind.entries) {
            assertEquals(TrackOutcome.PAUSE_TASK, TrackFailurePolicy.decide(track, ErrorKind.DISK_FULL))
        }
    }

    @Test fun `pembatalan tidak pernah menjadi peringatan`() {
        for (track in TrackKind.entries) {
            assertEquals(TrackOutcome.FAIL_TASK, TrackFailurePolicy.decide(track, ErrorKind.CANCELLED))
        }
    }

    @Test fun `teks peringatan menyebut jenis dan sebab`() {
        val notFound = TrackFailurePolicy.warningText(TrackKind.SUBTITLE, DownloadError(ErrorKind.NOT_FOUND, "x", 404))
        assertTrue(notFound, notFound.startsWith("Subtitle tidak terunduh"))
        assertTrue(notFound, notFound.contains("404"))
        assertTrue(notFound, notFound.contains("tetap berjalan"))

        val expired = TrackFailurePolicy.warningText(TrackKind.SUBTITLE, DownloadError(ErrorKind.LINK_EXPIRED, "x", 403))
        assertTrue(expired, expired.contains("kedaluwarsa") && expired.contains("403"))

        val net = TrackFailurePolicy.warningText(TrackKind.SUBTITLE, DownloadError(ErrorKind.TIMEOUT, "x"))
        assertTrue(net, net.contains("koneksi"))

        val other = TrackFailurePolicy.warningText(TrackKind.SUBTITLE, DownloadError(ErrorKind.SERVER_ERROR, "Server error 500"))
        assertTrue(other, other.contains("Server error 500"))
    }

    @Test fun `teks gagal menyebut jenis track`() {
        assertEquals("Gagal mengunduh audio: link mati", TrackFailurePolicy.failureText(TrackKind.AUDIO, DownloadError(ErrorKind.NOT_FOUND, "link mati")))
        assertTrue(TrackFailurePolicy.failureText(TrackKind.VIDEO, DownloadError(ErrorKind.NETWORK, "putus")).startsWith("Gagal mengunduh video"))
    }
}
