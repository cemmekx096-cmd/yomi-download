// app/src/main/java/id/yomi/app/download/http/ProgressTracker.kt
package id.yomi.app.download.http

import id.yomi.app.download.progress.ProgressThrottle
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Menghitung byte tertulis per potongan dan melaporkannya ke listener dengan frekuensi terbatas.
 * Aman dipakai banyak koneksi sekaligus.
 */
internal class ProgressTracker(
    indexes: List<Int>,
    initial: Map<Int, Long>,
    private val listener: RangeDownloadListener,
    intervalMs: Long,
    clock: () -> Long,
) {
    private val done = ConcurrentHashMap<Int, AtomicLong>()
    private val throttle = ProgressThrottle(intervalMs, clock)

    init {
        indexes.forEach { done[it] = AtomicLong((initial[it] ?: 0L).coerceAtLeast(0L)) }
    }

    fun doneOf(index: Int): Long = done[index]?.get() ?: 0L

    fun total(): Long = done.values.sumOf { it.get() }

    fun add(index: Int, bytes: Int) {
        done.getValue(index).addAndGet(bytes.toLong())
        emit(force = false)
    }

    fun reset(index: Int) {
        done.getValue(index).set(0L)
    }

    /** Laporan terakhir yang tidak dibatasi, dipanggil saat selesai, gagal, atau dibatalkan. */
    fun flush() = emit(force = true)

    @Synchronized
    private fun emit(force: Boolean) {
        val total = total()
        if (throttle.shouldEmit(total, force)) {
            listener.onProgress(total, done.mapValues { it.value.get() })
        }
    }
}
