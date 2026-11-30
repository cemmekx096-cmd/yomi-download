// app/src/main/java/id/yomi/app/download/net/RateLimiter.kt
package id.yomi.app.download.net

import kotlinx.coroutines.delay

/**
 * Pembatas kecepatan global: satu instance dipakai semua task dan semua koneksi, jadi batas
 * berlaku untuk total. Panggil [acquire] sebelum menulis setiap potongan data yang dibaca.
 * Batas bisa diubah kapan saja lewat [setBytesPerSec] (berlaku untuk pembacaan berikutnya).
 */
class RateLimiter(
    initialBytesPerSec: Long = 0L,
    nanoClock: () -> Long = System::nanoTime,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
) {
    private val bucket = TokenBucket(initialBytesPerSec, nanoClock)

    val isUnlimited: Boolean get() = bucket.isUnlimited

    /** Menunggu sampai [bytes] boleh lewat. Segera kembali bila tanpa batas. */
    suspend fun acquire(bytes: Int) {
        val waitMs = bucket.reserve(bytes.toLong())
        if (waitMs > 0L) sleeper(waitMs)
    }

    /** 0 atau negatif = tanpa batas. */
    fun setBytesPerSec(bytesPerSec: Long) = bucket.setRate(bytesPerSec)
}

/** Konversi satuan pengaturan (kilobit per detik) ke byte per detik. */
object SpeedLimits {
    /** kbps (kilobit/detik) ke byte/detik: kbps * 1000 / 8. Null atau <= 0 berarti tanpa batas (0). */
    fun kbpsToBytesPerSec(kbps: Int?): Long =
        if (kbps == null || kbps <= 0) 0L else kbps.toLong() * 1000L / 8L

    /** mbps ke kbps, dibulatkan. Nilai <= 0 menjadi 0. */
    fun mbpsToKbps(mbps: Double): Int =
        if (mbps <= 0.0) 0 else Math.round(mbps * 1000.0).toInt()
}
