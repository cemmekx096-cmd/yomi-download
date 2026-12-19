// app/src/main/java/id/yomi/app/stats/StatsText.kt
package id.yomi.app.stats

import id.yomi.app.contract.AppStats
import id.yomi.app.download.progress.DownloadFormat

data class StatRow(val label: String, val value: String)
data class StatSection(val title: String, val rows: List<StatRow>)

/** Teks layar Statistik. Murni; tidak bergantung Locale. */
object StatsText {

    /** "0 mnt", "45 mnt", "5 j", "12 j 30 mnt", "2 hari 3 j". Nilai negatif dianggap nol. */
    fun duration(ms: Long): String {
        val totalMin = ms.coerceAtLeast(0L) / 60_000L
        val days = totalMin / (24 * 60)
        val hours = (totalMin % (24 * 60)) / 60
        val mins = totalMin % 60
        return when {
            days > 0 -> if (hours > 0) "$days hari $hours j" else "$days hari"
            hours > 0 -> if (mins > 0) "$hours j $mins mnt" else "$hours j"
            else -> "$mins mnt"
        }
    }

    /** "12 dari 40 (30%)"; tanpa persen bila [total] nol. Persen dibulatkan ke bawah. */
    fun ratio(part: Int, total: Int): String =
        if (total <= 0) "$part dari $total" else "$part dari $total (${part * 100 / total}%)"

    /** True bila belum ada apa pun untuk ditampilkan. */
    fun isEmpty(s: AppStats): Boolean =
        s.librarySize == 0 && s.totalEpisodes == 0 && s.completedDownloads == 0 && s.failedDownloads == 0

    fun sections(s: AppStats): List<StatSection> = listOf(
        StatSection(
            "Ringkasan",
            listOf(
                StatRow("Anime di pustaka", "${s.librarySize}"),
                StatRow("Waktu menonton", duration(s.watchedDurationMs)),
                StatRow("Anime tamat ditonton", "${s.completedSeries}"),
            ),
        ),
        StatSection(
            "Entri",
            listOf(
                StatRow("Ikut cek episode baru", "${s.inGlobalUpdate}"),
                StatRow("Sedang ditonton", "${s.startedSeries}"),
                StatRow("Anime lokal", "${s.localSeries}"),
            ),
        ),
        StatSection(
            "Episode",
            listOf(
                StatRow("Total episode", "${s.totalEpisodes}"),
                StatRow("Sudah ditonton", ratio(s.watchedEpisodes, s.totalEpisodes)),
                StatRow("Sudah diunduh", "${s.downloadedEpisodes}"),
            ),
        ),
        StatSection(
            "Unduhan",
            listOf(
                StatRow("Ukuran terunduh", DownloadFormat.bytes(s.downloadedBytes)),
                StatRow("Unduhan selesai", "${s.completedDownloads}"),
                StatRow("Unduhan gagal", "${s.failedDownloads}"),
                StatRow(
                    "Kecepatan rata-rata (perkiraan)",
                    if (s.averageSpeedBytesPerSec > 0L) DownloadFormat.speed(s.averageSpeedBytesPerSec) else "—",
                ),
            ),
        ),
    )
}
