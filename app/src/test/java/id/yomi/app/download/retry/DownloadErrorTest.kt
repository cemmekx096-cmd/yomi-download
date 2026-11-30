// app/src/test/java/id/yomi/app/download/retry/DownloadErrorTest.kt
package id.yomi.app.download.retry

import java.io.EOFException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CancellationException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadErrorTest {

    private fun kind(code: Int) = DownloadError.fromHttpStatus(code).kind

    @Test fun `kode link ditolak jadi LINK_EXPIRED`() {
        assertEquals(ErrorKind.LINK_EXPIRED, kind(401))
        assertEquals(ErrorKind.LINK_EXPIRED, kind(403))
        assertEquals(ErrorKind.LINK_EXPIRED, kind(410))
    }

    @Test fun `kode lain dipetakan`() {
        assertEquals(ErrorKind.NOT_FOUND, kind(404))
        assertEquals(ErrorKind.TIMEOUT, kind(408))
        assertEquals(ErrorKind.VALIDATOR_CHANGED, kind(416))
        assertEquals(ErrorKind.RATE_LIMITED, kind(429))
        assertEquals(ErrorKind.RATE_LIMITED, kind(503))
        assertEquals(ErrorKind.SERVER_ERROR, kind(500))
        assertEquals(ErrorKind.SERVER_ERROR, kind(502))
        assertEquals(ErrorKind.CLIENT_ERROR, kind(400))
        assertEquals(ErrorKind.CLIENT_ERROR, kind(451))
        assertEquals(ErrorKind.UNKNOWN, kind(302))
    }

    @Test fun `retryAfter hanya dibawa oleh 429 dan 503`() {
        assertEquals(5000L, DownloadError.fromHttpStatus(429, 5000L).retryAfterMs)
        assertEquals(5000L, DownloadError.fromHttpStatus(503, 5000L).retryAfterMs)
        assertNull(DownloadError.fromHttpStatus(500, 5000L).retryAfterMs)
    }

    @Test fun `kode http disimpan`() {
        assertEquals(403, DownloadError.fromHttpStatus(403).httpCode)
    }

    @Test fun `throwable dikenali`() {
        assertEquals(ErrorKind.TIMEOUT, DownloadError.fromThrowable(SocketTimeoutException("x")).kind)
        assertEquals(ErrorKind.NETWORK, DownloadError.fromThrowable(UnknownHostException("h")).kind)
        assertEquals(ErrorKind.NETWORK, DownloadError.fromThrowable(SSLHandshakeException("s")).kind)
        assertEquals(ErrorKind.NETWORK, DownloadError.fromThrowable(EOFException()).kind)
        assertEquals(ErrorKind.NETWORK, DownloadError.fromThrowable(IOException("lain")).kind)
        assertEquals(ErrorKind.CANCELLED, DownloadError.fromThrowable(CancellationException()).kind)
        assertEquals(ErrorKind.UNKNOWN, DownloadError.fromThrowable(IllegalStateException("aneh")).kind)
    }

    @Test fun `rantai cause diperiksa`() {
        val wrapped = IOException("bungkus", SocketTimeoutException("dalam"))
        assertEquals(ErrorKind.TIMEOUT, DownloadError.fromThrowable(wrapped).kind)
    }

    @Test fun `ruang habis dikenali dari pesan`() {
        val a = IOException("write failed: ENOSPC (No space left on device)")
        assertEquals(ErrorKind.DISK_FULL, DownloadError.fromThrowable(a).kind)
        val b = RuntimeException("luar", IOException("No space left on device"))
        assertEquals(ErrorKind.DISK_FULL, DownloadError.fromThrowable(b).kind)
    }

    @Test fun `cause melingkar tidak menggantung`() {
        val e = IllegalStateException("a")
        e.initCause(IllegalArgumentException("b", e).also { })
        assertEquals(ErrorKind.UNKNOWN, DownloadError.fromThrowable(e).kind)
    }

    @Test fun `retryAfter detik`() {
        assertEquals(120_000L, DownloadError.parseRetryAfter("120", 0L))
        assertEquals(120_000L, DownloadError.parseRetryAfter(" 120 ", 0L))
        assertEquals(0L, DownloadError.parseRetryAfter("0", 0L))
    }

    @Test fun `retryAfter dibatasi sehari`() {
        assertEquals(86_400_000L, DownloadError.parseRetryAfter("999999999", 0L))
    }

    @Test fun `retryAfter tidak valid`() {
        assertNull(DownloadError.parseRetryAfter(null, 0L))
        assertNull(DownloadError.parseRetryAfter("", 0L))
        assertNull(DownloadError.parseRetryAfter("-5", 0L))
        assertNull(DownloadError.parseRetryAfter("besok", 0L))
    }

    @Test fun `retryAfter tanggal http`() {
        // Wed, 21 Oct 2015 07:28:00 GMT = 1445412480000 ms
        val target = 1_445_412_480_000L
        assertEquals(30_000L, DownloadError.parseRetryAfter("Wed, 21 Oct 2015 07:28:00 GMT", target - 30_000L))
        // tanggal sudah lewat -> 0
        assertEquals(0L, DownloadError.parseRetryAfter("Wed, 21 Oct 2015 07:28:00 GMT", target + 5_000L))
    }
}
