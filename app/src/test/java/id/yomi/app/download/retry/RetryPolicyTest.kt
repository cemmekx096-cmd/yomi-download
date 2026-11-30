// app/src/test/java/id/yomi/app/download/retry/RetryPolicyTest.kt
package id.yomi.app.download.retry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyTest {

    /** random 0.5 -> faktor jitter 1.0, jadi jeda pasti. */
    private fun policy(r: Double = 0.5, config: RetryConfig = RetryConfig()) = RetryPolicy(config) { r }

    private val net = DownloadError(ErrorKind.NETWORK, "jaringan")

    private fun delayOf(d: RetryDecision): Long = (d as RetryDecision.RetryAfter).delayMs

    @Test fun `backoff berlipat dua`() {
        val p = policy()
        assertEquals(1000L, delayOf(p.decide(net, 1)))
        assertEquals(2000L, delayOf(p.decide(net, 2)))
        assertEquals(4000L, delayOf(p.decide(net, 3)))
        assertEquals(16000L, delayOf(p.decide(net, 5)))
    }

    @Test fun `percobaan terakhir masih retry lalu gagal`() {
        val p = policy()
        assertTrue(p.decide(net, 5) is RetryDecision.RetryAfter)
        assertTrue(p.decide(net, 6) is RetryDecision.Fail)
    }

    @Test fun `jeda dibatasi maxDelay`() {
        val p = policy(config = RetryConfig(maxAttempts = 20, maxDelayMs = 30_000))
        assertEquals(30_000L, delayOf(p.decide(net, 10)))
    }

    @Test fun `jitter menjaga batas`() {
        assertEquals(750L, delayOf(policy(0.0).decide(net, 1)))
        assertEquals(1250L, delayOf(policy(1.0).decide(net, 1)))
        val capped = policy(1.0, RetryConfig(maxAttempts = 20)).decide(net, 10)
        assertEquals(30_000L, delayOf(capped))
    }

    @Test fun `rate limit jeda lebih lama dan kurangi koneksi`() {
        val d = policy().decide(DownloadError(ErrorKind.RATE_LIMITED, "429", 429), 1) as RetryDecision.RetryAfter
        assertEquals(10_000L, d.delayMs)
        assertTrue(d.reduceConcurrency)
    }

    @Test fun `rate limit menghormati retryAfter`() {
        val e = DownloadError(ErrorKind.RATE_LIMITED, "429", 429, retryAfterMs = 45_000L)
        assertEquals(45_000L, delayOf(policy().decide(e, 1)))
        val huge = e.copy(retryAfterMs = 9_999_999L)
        assertEquals(600_000L, delayOf(policy().decide(huge, 1)))
    }

    @Test fun `rate limit habis percobaan gagal`() {
        val e = DownloadError(ErrorKind.RATE_LIMITED, "429", 429)
        assertTrue(policy().decide(e, 6) is RetryDecision.Fail)
    }

    @Test fun `link kedaluwarsa minta link baru lalu gagal`() {
        val e = DownloadError(ErrorKind.LINK_EXPIRED, "403", 403)
        val p = policy()
        assertEquals(RetryDecision.RefreshLink, p.decide(e, 1, linkRefreshes = 0))
        assertEquals(RetryDecision.RefreshLink, p.decide(e, 1, linkRefreshes = 1))
        assertTrue(p.decide(e, 1, linkRefreshes = 2) is RetryDecision.Fail)
    }

    @Test fun `not found diperlakukan seperti link mati`() {
        val e = DownloadError(ErrorKind.NOT_FOUND, "404", 404)
        assertEquals(RetryDecision.RefreshLink, policy().decide(e, 1))
    }

    @Test fun `validator berubah mulai dari nol`() {
        val e = DownloadError(ErrorKind.VALIDATOR_CHANGED, "416", 416)
        assertEquals(RetryDecision.RestartFromZero, policy().decide(e, 1))
        assertTrue(policy().decide(e, 6) is RetryDecision.Fail)
    }

    @Test fun `range tidak didukung pakai satu koneksi`() {
        val e = DownloadError(ErrorKind.RANGE_NOT_SUPPORTED, "range")
        assertEquals(RetryDecision.UseSingleConnection, policy().decide(e, 1))
    }

    @Test fun `disk penuh menjeda`() {
        assertTrue(policy().decide(DownloadError(ErrorKind.DISK_FULL, "x"), 1) is RetryDecision.Pause)
    }

    @Test fun `dibatalkan berhenti`() {
        assertEquals(RetryDecision.Stop, policy().decide(DownloadError(ErrorKind.CANCELLED, "x"), 1))
    }

    @Test fun `client error langsung gagal`() {
        assertTrue(policy().decide(DownloadError(ErrorKind.CLIENT_ERROR, "400", 400), 1) is RetryDecision.Fail)
    }

    @Test fun `server error dan timeout diulang`() {
        assertTrue(policy().decide(DownloadError(ErrorKind.SERVER_ERROR, "500", 500), 1) is RetryDecision.RetryAfter)
        assertTrue(policy().decide(DownloadError(ErrorKind.TIMEOUT, "t"), 1) is RetryDecision.RetryAfter)
        assertTrue(policy().decide(DownloadError(ErrorKind.UNKNOWN, "?"), 1) is RetryDecision.RetryAfter)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `attempt kurang dari satu ditolak`() {
        policy().decide(net, 0)
    }
}
