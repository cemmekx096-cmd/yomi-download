// app/src/main/java/id/yomi/app/download/progress/SpeedMeter.kt
package id.yomi.app.download.progress

/**
 * Mengukur kecepatan unduh (byte per detik) dengan jendela geser, dan memperkirakan sisa waktu.
 * Aman dipakai banyak koneksi sekaligus. [clock] dalam milidetik, bisa diganti saat tes.
 */
class SpeedMeter(
    private val windowMs: Long = 5_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val times = ArrayDeque<Long>()
    private val sizes = ArrayDeque<Long>()
    private var windowBytes = 0L

    init {
        require(windowMs > 0) { "windowMs harus > 0" }
    }

    @Synchronized
    fun record(bytes: Long) {
        if (bytes <= 0L) return
        val now = clock()
        prune(now)
        times.addLast(now)
        sizes.addLast(bytes)
        windowBytes += bytes
    }

    /** Byte per detik dalam jendela terakhir. 0 bila belum ada data. */
    @Synchronized
    fun bytesPerSec(): Long {
        val now = clock()
        prune(now)
        if (times.isEmpty()) return 0L
        // Rentang minimal 1 detik agar satu potongan awal tidak terbaca sebagai kecepatan raksasa.
        val span = (now - times.first()).coerceIn(MIN_SPAN_MS, windowMs)
        // Byte pada sampel tertua tiba sebelum rentang ini dimulai, jadi tidak ikut dihitung bila ada
        // sampel lain. Tanpa ini, sampel yang jarang (mis. tiap 500 ms) membuat kecepatan membengkak sekitar 10 persen.
        val bytes = if (times.size > 1) windowBytes - sizes.first() else windowBytes
        return bytes * 1000L / span
    }

    /** Perkiraan sisa waktu (ms) untuk [remainingBytes]; null bila kecepatan belum diketahui. */
    fun etaMs(remainingBytes: Long): Long? {
        if (remainingBytes <= 0L) return 0L
        val speed = bytesPerSec()
        return if (speed <= 0L) null else remainingBytes * 1000L / speed
    }

    @Synchronized
    fun reset() {
        times.clear(); sizes.clear(); windowBytes = 0L
    }

    private fun prune(now: Long) {
        while (times.isNotEmpty() && now - times.first() > windowMs) {
            times.removeFirst()
            windowBytes -= sizes.removeFirst()
        }
    }

    private companion object {
        const val MIN_SPAN_MS = 1_000L
    }
}
