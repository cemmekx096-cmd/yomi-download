// app/src/main/java/id/yomi/app/download/manager/LiveProgress.kt
package id.yomi.app.download.manager

import id.yomi.app.download.progress.SpeedMeter
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Data yang hanya hidup selama unduhan berjalan dan tidak perlu disimpan: kecepatan dan perkiraan
 * sisa waktu per task. Pelaksana memanggil [update] tiap progres; UI menggabungkan [version] dengan
 * data database agar tampilan segar tanpa menulis kecepatan ke disk.
 */
class LiveProgress(
    private val clock: () -> Long = System::currentTimeMillis,
    private val windowMs: Long = 5_000L,
) {
    private class Entry(val meter: SpeedMeter) {
        var lastDone = -1L
        var done = 0L
        var total: Long? = null
    }

    private val entries = ConcurrentHashMap<Long, Entry>()
    private val _version = MutableStateFlow(0L)

    /** Naik setiap ada pembaruan atau penghapusan. */
    val version: StateFlow<Long> = _version

    fun update(taskId: Long, bytesDone: Long, bytesTotal: Long?) {
        val entry = entries.getOrPut(taskId) { Entry(SpeedMeter(windowMs, clock)) }
        synchronized(entry) {
            // Pembaruan pertama (mis. setelah lanjut) tidak menghitung byte lama sebagai kecepatan.
            val delta = if (entry.lastDone < 0) 0L else (bytesDone - entry.lastDone).coerceAtLeast(0L)
            entry.lastDone = bytesDone
            entry.done = bytesDone
            entry.total = bytesTotal
            entry.meter.record(delta)
        }
        _version.update { it + 1 }
    }

    fun speedBytesPerSec(taskId: Long): Long = entries[taskId]?.meter?.bytesPerSec() ?: 0L

    /** Perkiraan sisa waktu dalam detik; null bila ukuran atau kecepatan belum diketahui. */
    fun etaSeconds(taskId: Long): Long? {
        val entry = entries[taskId] ?: return null
        val remaining = synchronized(entry) { entry.total?.let { it - entry.done } } ?: return null
        val ms = entry.meter.etaMs(remaining.coerceAtLeast(0L)) ?: return null
        return (ms + 999L) / 1000L
    }

    fun remove(taskId: Long) {
        if (entries.remove(taskId) != null) _version.update { it + 1 }
    }
}
