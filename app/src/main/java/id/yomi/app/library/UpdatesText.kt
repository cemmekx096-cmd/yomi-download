// app/src/main/java/id/yomi/app/library/UpdatesText.kt
package id.yomi.app.library

/** Teks tampilan tab Diperbarui. Murni. */
object UpdatesText {

    /** "Episode 12 baru" untuk satu, "3 episode baru (sampai Episode 12)" untuk beberapa. */
    fun line(item: UpdateItem): String {
        val latest = "Episode ${DetailProgress.formatNumber(item.latestNumber)}"
        return if (item.newCount <= 1) "$latest baru" else "${item.newCount} episode baru (sampai $latest)"
    }

    /** Ringkasan satu putaran cek untuk ditampilkan ke pengguna. */
    fun summary(report: UpdateReport): String {
        val head = when {
            report.checked == 0 && report.failed == 0 && report.skipped == 0 -> "Belum ada anime yang disukai"
            report.newEpisodes > 0 -> "${report.newEpisodes} episode baru ditemukan"
            else -> "Tidak ada episode baru"
        }
        val tail = buildList {
            if (report.checked > 0) add("${report.checked} diperiksa")
            if (report.failed > 0) add("${report.failed} gagal")
            if (report.skipped > 0) add("${report.skipped} dilewati")
        }
        return if (tail.isEmpty()) head else "$head · ${tail.joinToString(", ")}"
    }
}
