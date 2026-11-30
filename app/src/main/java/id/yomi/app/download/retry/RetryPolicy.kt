// app/src/main/java/id/yomi/app/download/retry/RetryPolicy.kt
package id.yomi.app.download.retry

/** Apa yang harus dilakukan pengunduh setelah satu kegagalan. */
sealed interface RetryDecision {
    /** Coba lagi setelah [delayMs]. [reduceConcurrency] true berarti kurangi koneksi paralel dulu. */
    data class RetryAfter(val delayMs: Long, val reduceConcurrency: Boolean = false) : RetryDecision

    /** Minta URL baru dari sumber (resolveMedia), lalu coba lagi. */
    data object RefreshLink : RetryDecision

    /** Buang bagian yang sudah ada dan mulai dari nol (file di server berubah). */
    data object RestartFromZero : RetryDecision

    /** Server tidak mendukung Range: unduh dengan satu koneksi. */
    data object UseSingleConnection : RetryDecision

    /** Jeda task dan beri tahu pengguna (mis. ruang habis). Tidak dihitung gagal. */
    data class Pause(val reason: String) : RetryDecision

    /** Task gagal. [reason] ditampilkan sebagai pesan singkat. */
    data class Fail(val reason: String) : RetryDecision

    /** Dibatalkan pengguna: berhenti tanpa mengubah status. */
    data object Stop : RetryDecision
}

data class RetryConfig(
    /** Jumlah kegagalan beruntun yang masih dicoba ulang. */
    val maxAttempts: Int = 5,
    val baseDelayMs: Long = 1_000,
    val maxDelayMs: Long = 30_000,
    /** Dasar jeda untuk 429 dan 503, lebih lama dari kegagalan biasa. */
    val rateLimitBaseDelayMs: Long = 10_000,
    val rateLimitMaxDelayMs: Long = 120_000,
    /** Batas jeda yang diminta header Retry-After. */
    val maxRetryAfterMs: Long = 600_000,
    /** Berapa kali link boleh diminta ulang untuk satu bagian. */
    val maxLinkRefreshes: Int = 2,
    /** Acak jeda sebesar plus minus pecahan ini (0.25 = 25 persen) agar banyak koneksi tidak serentak. */
    val jitterFraction: Double = 0.25,
)

/**
 * Aturan retry dan jeda (backoff eksponensial dengan jitter). Murni: tidak tidur, tidak menyentuh
 * jaringan; hanya memutuskan. [random] mengembalikan angka 0 sampai kurang dari 1 dan bisa diganti
 * saat tes supaya hasilnya pasti.
 */
class RetryPolicy(
    private val config: RetryConfig = RetryConfig(),
    private val random: () -> Double = { Math.random() },
) {
    /**
     * [attempt] adalah jumlah kegagalan sejauh ini untuk bagian yang sama, dihitung termasuk yang baru
     * saja terjadi (kegagalan pertama = 1). [linkRefreshes] adalah berapa kali link sudah diminta ulang.
     */
    fun decide(error: DownloadError, attempt: Int, linkRefreshes: Int = 0): RetryDecision {
        require(attempt >= 1) { "attempt dimulai dari 1, dapat $attempt" }
        val exhausted = attempt > config.maxAttempts
        return when (error.kind) {
            ErrorKind.CANCELLED -> RetryDecision.Stop

            ErrorKind.DISK_FULL -> RetryDecision.Pause("Ruang penyimpanan habis. Kosongkan ruang lalu lanjutkan.")

            ErrorKind.LINK_EXPIRED, ErrorKind.NOT_FOUND ->
                if (linkRefreshes < config.maxLinkRefreshes) {
                    RetryDecision.RefreshLink
                } else {
                    RetryDecision.Fail("${error.message}. Link baru dari sumber tidak membantu.")
                }

            ErrorKind.VALIDATOR_CHANGED ->
                if (exhausted) fail(error, attempt) else RetryDecision.RestartFromZero

            ErrorKind.RANGE_NOT_SUPPORTED -> RetryDecision.UseSingleConnection

            ErrorKind.CLIENT_ERROR -> RetryDecision.Fail(error.message)

            ErrorKind.RATE_LIMITED ->
                if (exhausted) {
                    fail(error, attempt)
                } else {
                    val backoff = backoffMs(attempt, config.rateLimitBaseDelayMs, config.rateLimitMaxDelayMs)
                    val requested = error.retryAfterMs?.coerceIn(0L, config.maxRetryAfterMs) ?: 0L
                    RetryDecision.RetryAfter(maxOf(backoff, requested), reduceConcurrency = true)
                }

            ErrorKind.TIMEOUT, ErrorKind.NETWORK, ErrorKind.SERVER_ERROR, ErrorKind.UNKNOWN ->
                if (exhausted) {
                    fail(error, attempt)
                } else {
                    RetryDecision.RetryAfter(backoffMs(attempt, config.baseDelayMs, config.maxDelayMs))
                }
        }
    }

    /**
     * Jeda untuk kegagalan ke-[attempt]: base * 2^(attempt-1), dibatasi [maxMs], lalu diacak
     * sebesar jitter dan dibatasi lagi.
     */
    fun backoffMs(attempt: Int, baseMs: Long, maxMs: Long): Long {
        val exponent = (attempt - 1).coerceIn(0, 30)
        val raw = (baseMs.toDouble() * (1L shl exponent).toDouble()).coerceAtMost(maxMs.toDouble())
        val jitter = 1.0 + (random() * 2.0 - 1.0) * config.jitterFraction
        return (raw * jitter).toLong().coerceIn(0L, maxMs)
    }

    private fun fail(error: DownloadError, attempt: Int): RetryDecision =
        RetryDecision.Fail("Gagal setelah $attempt percobaan: ${error.message}")
}
