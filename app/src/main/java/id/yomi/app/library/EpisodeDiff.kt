// app/src/main/java/id/yomi/app/library/EpisodeDiff.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId

/**
 * Hasil membandingkan daftar episode tersimpan dengan yang baru diambil dari sumber.
 *  - [added]: id yang belum ada sebelumnya, urutan mengikuti sumber.
 *  - [removed]: id yang ada sebelumnya tetapi hilang dari sumber.
 *  - [isFirstSync]: tidak ada episode tersimpan; semua episode dianggap baru diketahui, tetapi BUKAN
 *    "episode baru" untuk pengguna (jangan munculkan lencana atau isi Diperbarui).
 */
data class EpisodeDiff(
    val added: List<EpisodeId>,
    val removed: List<EpisodeId>,
    val isFirstSync: Boolean,
) {
    /** Episode yang layak masuk Diperbarui dan lencana. */
    val newForUser: List<EpisodeId> get() = if (isFirstSync) emptyList() else added

    companion object {
        fun compute(stored: Collection<EpisodeId>, fetched: List<EpisodeId>): EpisodeDiff {
            val storedSet = stored.toHashSet()
            val fetchedSet = fetched.toHashSet()
            val added = fetched.filter { it !in storedSet }.distinct()
            val removed = stored.filter { it !in fetchedSet }.distinct()
            return EpisodeDiff(added, removed, isFirstSync = storedSet.isEmpty())
        }
    }
}
