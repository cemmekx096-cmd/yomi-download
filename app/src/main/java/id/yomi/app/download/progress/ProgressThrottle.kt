// app/src/main/java/id/yomi/app/download/progress/ProgressThrottle.kt
package id.yomi.app.download.progress

/**
 * Membatasi seberapa sering progres dilaporkan atau ditulis ke database. Pembacaan data bisa terjadi
 * ratusan kali per detik; menulis tiap kali akan membebani penyimpanan dan UI.
 *
 * [shouldEmit] true bila: pertama kali, atau [force], atau sudah lewat [minIntervalMs] dan jumlah
 * byte berubah. Tidak aman untuk banyak thread; pakai satu instance per task di satu coroutine
 * pelapor (atau bungkus sendiri).
 */
class ProgressThrottle(
    private val minIntervalMs: Long = 1_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var lastEmitAt = 0L
    private var lastBytes = -1L

    init {
        require(minIntervalMs >= 0) { "minIntervalMs tidak boleh negatif" }
    }

    fun shouldEmit(totalBytes: Long, force: Boolean = false): Boolean {
        val now = clock()
        val first = lastBytes < 0L
        val due = now - lastEmitAt >= minIntervalMs && totalBytes != lastBytes
        if (first || force || due) {
            lastEmitAt = now
            lastBytes = totalBytes
            return true
        }
        return false
    }

    fun reset() {
        lastEmitAt = 0L
        lastBytes = -1L
    }
}
