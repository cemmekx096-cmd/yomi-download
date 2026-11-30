// app/src/main/java/id/yomi/app/download/net/TokenBucket.kt
package id.yomi.app.download.net

/**
 * Ember token untuk membatasi kecepatan (byte per detik). Model reservasi: [reserve] langsung
 * mengambil token (boleh jadi utang/negatif) dan mengembalikan berapa milidetik pemanggil harus
 * menunggu. Tidak tidur sendiri, jadi mudah dites dengan jam palsu.
 *
 * [ratePerSec] <= 0 berarti tanpa batas. Kapasitas (burst) = rate * [burstSeconds].
 */
class TokenBucket(
    ratePerSec: Long,
    private val nanoClock: () -> Long = System::nanoTime,
    private val burstSeconds: Double = 1.0,
) {
    private var rate: Long = ratePerSec
    private var capacity: Double = capacityFor(ratePerSec)
    private var tokens: Double = capacity
    private var lastNanos: Long = nanoClock()

    val isUnlimited: Boolean
        @Synchronized get() = rate <= 0L

    /** Mengambil [bytes] token. Hasil: milidetik yang harus ditunggu (0 bila cukup). */
    @Synchronized
    fun reserve(bytes: Long): Long {
        if (rate <= 0L || bytes <= 0L) return 0L
        refill()
        tokens -= bytes.toDouble()
        if (tokens >= 0.0) return 0L
        val waitSeconds = -tokens / rate.toDouble()
        return Math.ceil(waitSeconds * 1000.0).toLong()
    }

    /** Mengubah batas. Token yang ada dipotong ke kapasitas baru; utang tetap dibawa. */
    @Synchronized
    fun setRate(ratePerSec: Long) {
        refill()
        rate = ratePerSec
        capacity = capacityFor(ratePerSec)
        if (tokens > capacity) tokens = capacity
        if (rate <= 0L) tokens = 0.0
    }

    private fun refill() {
        val now = nanoClock()
        val elapsed = now - lastNanos
        lastNanos = now
        if (elapsed <= 0L || rate <= 0L) return // jam mundur: tidak menambah token
        tokens = minOf(capacity, tokens + elapsed / 1_000_000_000.0 * rate)
    }

    private fun capacityFor(ratePerSec: Long): Double =
        if (ratePerSec <= 0L) 0.0 else ratePerSec * burstSeconds
}
