// app/src/main/java/id/yomi/app/library/ResumeTargetCalculator.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.ResumeLabel
import id.yomi.app.contract.ResumeTarget

/** Keadaan tonton satu episode, cukup untuk menentukan tombol play melayang. */
data class EpisodeProgress(
    val id: EpisodeId,
    val number: Float,
    val watched: Boolean,
    val positionMs: Long,
    /** 0 bila tidak pernah ditonton. */
    val lastWatchedAtMillis: Long,
)

/**
 * Menentukan label dan tujuan tombol play di halaman anime.
 *  - Tidak ada episode: tidak ada tujuan (START).
 *  - Semua episode ditonton: REWATCH, mulai dari episode bernomor terkecil, posisi 0.
 *  - Ada episode yang sedang ditonton (belum selesai, posisi > 0): CONTINUE di episode yang terakhir
 *    ditonton, pada posisinya.
 *  - Selain itu: episode belum ditonton pertama setelah episode ditonton bernomor tertinggi (atau yang
 *    pertama bila belum ada yang ditonton atau tak ada yang tersisa di depan). Label CONTINUE bila
 *    sudah ada yang ditonton, START bila belum.
 * Aturan ini rancanganku (kontrak hanya menyebut tiga label); sesuaikan bila ingin lain.
 */
object ResumeTargetCalculator {

    fun calculate(episodes: List<EpisodeProgress>): ResumeTarget {
        if (episodes.isEmpty()) return ResumeTarget(null, ResumeLabel.START, 0L)
        val byNumber = episodes.sortedBy { it.number }

        if (byNumber.all { it.watched }) {
            return ResumeTarget(byNumber.first().id, ResumeLabel.REWATCH, 0L)
        }

        val inProgress = byNumber
            .filter { !it.watched && it.positionMs > 0L }
            .maxByOrNull { it.lastWatchedAtMillis }
        if (inProgress != null) return ResumeTarget(inProgress.id, ResumeLabel.CONTINUE, inProgress.positionMs)

        val highestWatched = byNumber.filter { it.watched }.maxOfOrNull { it.number }
        val next = if (highestWatched == null) {
            byNumber.first { !it.watched }
        } else {
            byNumber.firstOrNull { !it.watched && it.number > highestWatched } ?: byNumber.first { !it.watched }
        }
        val label = if (highestWatched != null) ResumeLabel.CONTINUE else ResumeLabel.START
        return ResumeTarget(next.id, label, 0L)
    }
}
