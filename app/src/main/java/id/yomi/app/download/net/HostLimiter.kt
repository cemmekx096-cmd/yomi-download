// app/src/main/java/id/yomi/app/download/net/HostLimiter.kt
package id.yomi.app.download.net

import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Membatasi jumlah koneksi bersamaan ke satu host (semua task dihitung bersama), supaya server tidak
 * menolak atau memblokir karena terlalu banyak koneksi. Batas bisa diubah kapan saja, misalnya
 * dikurangi sementara saat kena 429.
 *
 * Bila batas diturunkan di bawah jumlah koneksi aktif, koneksi yang sudah berjalan tidak dipotong;
 * permintaan baru menunggu sampai jumlah aktif turun di bawah batas.
 */
class HostLimiter(defaultLimit: Int = 8) {

    private val lock = Any()
    private var defaultLimit: Int = defaultLimit.coerceAtLeast(1)
    private val overrides = HashMap<String, Int>()
    private val gates = HashMap<String, Gate>()

    /** Menjalankan [block] setelah mendapat jatah koneksi untuk host dari [url]; jatah dikembalikan di akhir. */
    suspend fun <T> withPermit(url: String, block: suspend () -> T): T {
        val gate = gateFor(hostOf(url))
        gate.acquire()
        try {
            return block()
        } finally {
            gate.release()
        }
    }

    /** Mengubah batas bawaan untuk semua host yang tidak punya batas khusus. */
    fun setDefaultLimit(limit: Int) {
        val value = limit.coerceAtLeast(1)
        val toUpdate: List<Gate>
        synchronized(lock) {
            defaultLimit = value
            toUpdate = gates.filterKeys { it !in overrides }.values.toList()
        }
        toUpdate.forEach { it.setLimit(value) }
    }

    /** Batas khusus satu host. */
    fun setLimit(host: String, limit: Int) {
        val value = limit.coerceAtLeast(1)
        val key = host.lowercase()
        val gate: Gate?
        synchronized(lock) {
            overrides[key] = value
            gate = gates[key]
        }
        gate?.setLimit(value)
    }

    /** Menghapus batas khusus; host kembali memakai batas bawaan. */
    fun clearLimit(host: String) {
        val key = host.lowercase()
        val gate: Gate?
        val value: Int
        synchronized(lock) {
            overrides.remove(key)
            gate = gates[key]
            value = defaultLimit
        }
        gate?.setLimit(value)
    }

    /** Menghapus semua batas khusus (mis. yang diturunkan saat 429); semua host kembali ke batas bawaan. */
    fun clearAllLimits() {
        val toUpdate: List<Gate>
        val value: Int
        synchronized(lock) {
            overrides.clear()
            value = defaultLimit
            toUpdate = gates.values.toList()
        }
        toUpdate.forEach { it.setLimit(value) }
    }

    fun limitFor(host: String): Int = synchronized(lock) { overrides[host.lowercase()] ?: defaultLimit }

    /** Jumlah koneksi aktif ke host (untuk log dan tes). */
    fun activeFor(host: String): Int {
        val gate = synchronized(lock) { gates[host.lowercase()] }
        return gate?.activeCount() ?: 0
    }

    private fun gateFor(host: String): Gate = synchronized(lock) {
        gates.getOrPut(host) { Gate(overrides[host] ?: defaultLimit) }
    }

    companion object {
        /** Host dari URL, huruf kecil, tanpa port dan tanpa user info. Kosong bila tidak terbaca. */
        fun hostOf(url: String): String {
            val afterScheme = url.substringAfter("://", "")
            if (afterScheme.isEmpty()) return ""
            val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
            val noUser = authority.substringAfterLast('@')
            val host = if (noUser.startsWith("[")) noUser.substringBefore(']') + "]" else noUser.substringBefore(':')
            return host.lowercase()
        }
    }
}

/** Gerbang dengan batas yang bisa berubah dan antrean tunggu berurutan. */
internal class Gate(private var limit: Int) {

    private class Waiter(val cont: CancellableContinuation<Unit>) {
        var granted = false
    }

    private val lock = Any()
    private var active = 0
    private val waiters = ArrayDeque<Waiter>()

    fun activeCount(): Int = synchronized(lock) { active }

    suspend fun acquire() {
        val immediate = synchronized(lock) {
            if (active < limit && waiters.isEmpty()) { active++; true } else false
        }
        if (immediate) return
        var waiter: Waiter? = null
        try {
            suspendCancellableCoroutine<Unit> { cont ->
                val w = Waiter(cont)
                waiter = w
                val grantNow = synchronized(lock) {
                    if (active < limit && waiters.isEmpty()) { active++; w.granted = true; true }
                    else { waiters.addLast(w); false }
                }
                if (grantNow) cont.resume(Unit)
            }
        } catch (e: CancellationException) {
            val w = waiter
            if (w != null) {
                val giveBack = synchronized(lock) {
                    if (w.granted) true else { waiters.remove(w); false }
                }
                if (giveBack) release()
            }
            throw e
        }
    }

    fun release() {
        val toResume = synchronized(lock) {
            active--
            grantWaiters()
        }
        toResume.forEach { it.cont.resume(Unit) }
    }

    fun setLimit(newLimit: Int) {
        val toResume = synchronized(lock) {
            limit = newLimit
            grantWaiters()
        }
        toResume.forEach { it.cont.resume(Unit) }
    }

    /** Dipanggil di dalam lock. Mengembalikan penunggu yang kini mendapat jatah. */
    private fun grantWaiters(): List<Waiter> {
        val granted = ArrayList<Waiter>()
        while (active < limit && waiters.isNotEmpty()) {
            val w = waiters.removeFirst()
            w.granted = true
            active++
            granted += w
        }
        return granted
    }
}
