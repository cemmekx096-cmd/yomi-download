// app/src/main/java/id/yomi/app/download/http/RetryRunner.kt
package id.yomi.app.download.http

import id.yomi.app.download.net.DownloadFailure
import id.yomi.app.download.net.HostLimiter
import id.yomi.app.download.retry.RetryDecision
import id.yomi.app.download.retry.RetryPolicy
import kotlinx.coroutines.CancellationException

/** Sinyal dari RetryRunner ke pengunduh: hentikan dengan hasil, ulang dari nol, atau pakai satu koneksi. */
internal class DownloadSignal(val kind: Kind, val result: RangeResult? = null) :
    Exception(null, null, false, false) {
    enum class Kind { TERMINAL, RESTART, SINGLE }
}

/**
 * Menjalankan satu pekerjaan dengan aturan retry: mengulang, meminta link baru, menurunkan batas
 * koneksi saat dibatasi server. Hitungan percobaan kembali ke nol bila pekerjaan sempat membuat
 * kemajuan sebelum gagal, sehingga unduhan panjang yang putus sesekali tidak kehabisan percobaan.
 */
internal class RetryRunner(
    private val policy: RetryPolicy,
    private val link: LinkHolder,
    private val hostLimiter: HostLimiter,
    private val sleeper: suspend (Long) -> Unit,
    private val listener: RangeDownloadListener,
    private val log: (String) -> Unit,
) {
    /** [block] menerima link saat ini dan fungsi yang harus dipanggil setiap ada kemajuan. */
    suspend fun <T> run(label: String, block: suspend (LinkInfo, () -> Unit) -> T): T {
        var attempt = 0
        var refreshes = 0
        var progressed = false
        while (true) {
            val snap = link.snapshot()
            try {
                return block(snap.info) { progressed = true }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = DownloadFailure.errorOf(e)
                if (progressed) {
                    attempt = 0
                    refreshes = 0
                    progressed = false
                }
                attempt++
                when (val decision = policy.decide(error, attempt, refreshes)) {
                    is RetryDecision.RetryAfter -> {
                        if (decision.reduceConcurrency) reduceHostLimit(snap.info.url)
                        log("[$label] gagal (${error.kind}), ulang #$attempt dalam ${decision.delayMs} ms: ${error.message}")
                        listener.onRetry(error, attempt, decision.delayMs)
                        sleeper(decision.delayMs)
                    }
                    RetryDecision.RefreshLink -> {
                        log("[$label] link ditolak (${error.kind}), meminta link baru")
                        val fresh = try {
                            link.refresh(snap.version)
                        } catch (c: CancellationException) {
                            throw c
                        } catch (t: Exception) {
                            log("[$label] gagal meminta link baru: ${t.message}")
                            null
                        }
                        if (fresh == null) terminal(RangeResult.Failed(error, "Link kedaluwarsa dan link baru tidak bisa didapat dari sumber."))
                        refreshes++
                    }
                    RetryDecision.RestartFromZero -> {
                        log("[$label] file di server berubah, mulai dari nol")
                        throw DownloadSignal(DownloadSignal.Kind.RESTART)
                    }
                    RetryDecision.UseSingleConnection -> {
                        log("[$label] server tidak mendukung Range, pindah ke satu koneksi")
                        throw DownloadSignal(DownloadSignal.Kind.SINGLE)
                    }
                    is RetryDecision.Pause -> terminal(RangeResult.Paused(decision.reason))
                    is RetryDecision.Fail -> terminal(RangeResult.Failed(error, decision.reason))
                    RetryDecision.Stop -> throw CancellationException("Dibatalkan")
                }
            }
        }
    }

    private fun terminal(result: RangeResult): Nothing = throw DownloadSignal(DownloadSignal.Kind.TERMINAL, result)

    private fun reduceHostLimit(url: String) {
        val host = HostLimiter.hostOf(url)
        val reduced = (hostLimiter.limitFor(host) - 1).coerceAtLeast(1)
        hostLimiter.setLimit(host, reduced)
        log("batas koneksi $host diturunkan menjadi $reduced")
    }
}
