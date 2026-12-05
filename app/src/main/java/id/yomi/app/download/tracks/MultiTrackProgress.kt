// app/src/main/java/id/yomi/app/download/tracks/MultiTrackProgress.kt
package id.yomi.app.download.tracks

import id.yomi.app.download.model.TrackKind

/**
 * Progres gabungan satu tugas yang berisi beberapa track. Tiap track punya bobot menurut ukurannya
 * (byte) bila semua ukuran sudah diketahui; sebelum itu memakai bobot perkiraan (video 90%, audio 8%,
 * subtitle 2%, dibagi ulang di antara track yang ada). Persen tidak pernah turun, dan tidak mencapai
 * 100 sebelum semua track selesai. Track yang dilewati (gagal dengan peringatan) tidak dihitung.
 *
 * Tidak aman dipakai dari banyak thread tanpa penguncian; dipanggil dari satu coroutine pelaksana.
 * Murni, tanpa Android.
 */
class MultiTrackProgress(private val kinds: List<TrackKind>) {

    private class State {
        var done = 0L
        var total: Long? = null
        var finished = false
        var skipped = false
    }

    private val states = kinds.map { State() }
    private var lastPercent = 0

    init {
        require(kinds.isNotEmpty()) { "Minimal satu track" }
    }

    /** Memperbarui byte terunduh dan total (bila diketahui) track ke-[index]. */
    fun update(index: Int, done: Long, total: Long?) {
        val s = states[index]
        if (s.finished || s.skipped) return
        s.done = done.coerceAtLeast(0L)
        s.total = total?.takeIf { it > 0L }
    }

    /** Track selesai; ukurannya tepat [size] byte. */
    fun finish(index: Int, size: Long) {
        val s = states[index]
        s.done = size.coerceAtLeast(0L)
        s.total = s.done
        s.finished = true
        s.skipped = false
    }

    /** Track dilewati (gagal dengan peringatan); keluar dari perhitungan. */
    fun skip(index: Int) {
        val s = states[index]
        s.skipped = true
        s.finished = false
    }

    /** Jenis track yang sedang diunduh (yang pertama belum selesai dan belum dilewati), null bila semua beres. */
    fun currentKind(): TrackKind? = kinds.indices.firstOrNull { !states[it].finished && !states[it].skipped }?.let { kinds[it] }

    val allDone: Boolean get() = states.all { it.finished || it.skipped }

    fun bytesDone(): Long = states.filter { !it.skipped }.sumOf { it.done }

    /** Total byte bila SEMUA track aktif sudah diketahui ukurannya, selain itu null. */
    fun bytesTotal(): Long? {
        val active = states.filter { !it.skipped }
        if (active.any { it.total == null }) return null
        return active.sumOf { it.total!! }
    }

    /** 0..100. Naik terus; 100 hanya bila [allDone]. */
    fun percent(): Int {
        val active = kinds.indices.filter { !states[it].skipped }
        if (active.isEmpty()) return lastPercent
        val byBytes = active.all { states[it].total != null }
        val weights = active.associateWith { i ->
            if (byBytes) states[i].total!!.toDouble() else defaultWeight(kinds[i], active.map { kinds[it] })
        }
        val sum = weights.values.sum()
        if (sum <= 0.0) return lastPercent
        var acc = 0.0
        for (i in active) {
            val s = states[i]
            val fraction = when {
                s.finished -> 1.0
                s.total != null -> (s.done.toDouble() / s.total!!).coerceIn(0.0, 1.0)
                else -> 0.0
            }
            acc += weights.getValue(i) * fraction
        }
        var p = (acc / sum * 100.0).toInt()
        if (!allDone) p = p.coerceAtMost(99)
        if (allDone) p = 100
        if (p > lastPercent) lastPercent = p
        return lastPercent
    }

    private fun defaultWeight(kind: TrackKind, present: List<TrackKind>): Double {
        val raw = { k: TrackKind ->
            when (k) {
                TrackKind.VIDEO -> 90.0
                TrackKind.AUDIO -> 8.0
                TrackKind.SUBTITLE -> 2.0
            }
        }
        return raw(kind) / present.sumOf { raw(it) }
    }
}
