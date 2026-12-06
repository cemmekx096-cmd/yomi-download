// app/src/main/java/id/yomi/app/download/service/NoticeTracker.kt
package id.yomi.app.download.service

/** Hasil perbandingan: notifikasi yang perlu dikirim dan id tugas yang notifikasinya perlu dihapus. */
data class NoticeDiff(
    val toPost: List<AttentionNotice>,
    val toCancel: List<Long>,
) {
    val isEmpty: Boolean get() = toPost.isEmpty() && toCancel.isEmpty()
}

/**
 * Mengingat notifikasi perhatian yang sudah dikirim supaya yang sama tidak dikirim ulang tiap
 * daftar tugas berubah (progres unduhan lain berubah dua kali per detik; tanpa ini notifikasi
 * akan berkedip dan berbunyi terus). Murni: hanya membandingkan, tidak menyentuh Android.
 *
 * Aturan:
 *  - Notifikasi baru, atau notifikasi tugas yang sama dengan [AttentionNotice.key] berbeda: dikirim.
 *  - Notifikasi yang kuncinya sama: dilewati.
 *  - Tugas yang sudah tidak butuh perhatian (dipilih pengguna, dilanjutkan, dibatalkan): dihapus.
 */
class NoticeTracker {

    private val posted = HashMap<Long, String>()

    @Synchronized
    fun diff(current: List<AttentionNotice>): NoticeDiff {
        val toPost = ArrayList<AttentionNotice>()
        val seen = HashSet<Long>()
        for (notice in current) {
            seen += notice.taskId
            if (posted[notice.taskId] != notice.key) {
                toPost += notice
                posted[notice.taskId] = notice.key
            }
        }
        val gone = posted.keys.filter { it !in seen }
        gone.forEach { posted.remove(it) }
        return NoticeDiff(toPost, gone.sorted())
    }

    /** Melupakan semuanya (mis. layanan dimulai ulang dan notifikasi lama sudah dihapus sistem). */
    @Synchronized
    fun clear() {
        posted.clear()
    }
}
