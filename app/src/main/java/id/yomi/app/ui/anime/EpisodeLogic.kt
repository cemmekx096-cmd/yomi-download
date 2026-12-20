// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeLogic.kt
package id.yomi.app.ui.anime

import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDisplay
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Nomor episode tanpa ".0" bila bulat: 5.0 jadi "5", 5.5 tetap "5.5". */
fun formatEpisodeNumber(number: Float): String =
    if (number % 1f == 0f) number.toInt().toString() else number.toString()

/** Jam penonton: "24:15" di bawah satu jam, "1:00:14" bila lebih. Nilai negatif dianggap 0. */
fun formatClock(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

private val MonthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** Tanggal unggah ringkas berbahasa Indonesia, mis. "10 Nov 2026". Nama bulan ditulis sendiri agar sama di semua perangkat. */
fun formatEpisodeDate(millis: Long, zone: TimeZone = TimeZone.getDefault()): String {
    val calendar = Calendar.getInstance(zone).apply { timeInMillis = millis }
    val day = calendar.get(Calendar.DAY_OF_MONTH)
    val month = MonthNames[calendar.get(Calendar.MONTH)]
    return "$day $month ${calendar.get(Calendar.YEAR)}"
}

/** Baris waktu di bawah judul episode (tanggal unggah atau pembaruan), mis. "10 Nov 2026". Null bila tidak diketahui. */
fun episodeDateLabel(episode: Episode, zone: TimeZone = TimeZone.getDefault()): String? =
    episode.uploadedAtMillis?.let { formatEpisodeDate(it, zone) }

/** Episode bernomor terkecil di daftar yang tampil; dipakai menu "Mulai dari awal". */
fun firstEpisodeId(episodes: List<Episode>): EpisodeId? = episodes.minByOrNull { it.number }?.id

/** Posisi tonton dan (bila diketahui) durasi total, sudah diformat untuk label "Progres". */
data class EpisodeProgress(val position: String, val duration: String?)

/** Label progres hanya untuk episode yang belum selesai ditonton tetapi sudah pernah dimulai. */
fun episodeProgress(episode: Episode): EpisodeProgress? {
    if (episode.isWatched || episode.watchedPositionMs <= 0L) return null
    val duration = episode.durationMs?.takeIf { it > 0L }
    return EpisodeProgress(
        position = formatClock(episode.watchedPositionMs),
        duration = duration?.let(::formatClock),
    )
}

/**
 * Apakah judul tiap episode berbeda-beda. Bila semua judul yang terisi sama (atau semuanya kosong), judul
 * tidak berguna sebagai pembeda dan daftar cukup menampilkan "Episode N". Dihitung dari daftar LENGKAP, bukan
 * yang tersaring, supaya tampilan tidak berubah hanya karena filter.
 */
fun episodeTitlesVary(episodes: List<Episode>): Boolean =
    episodes.mapNotNull { it.title?.trim()?.takeIf { title -> title.isNotEmpty() } }.distinct().size > 1

/**
 * Judul sendiri dipakai bila mode Tampilan = Judul, judul antar-episode memang berbeda ([titlesVary]),
 * dan episode ini punya judul. Selain itu yang tampil "Episode N".
 */
fun showsEpisodeTitle(episode: Episode, display: EpisodeDisplay, titlesVary: Boolean): Boolean =
    display == EpisodeDisplay.TITLE && titlesVary && !episode.title.isNullOrBlank()

/**
 * Gambar kecil hanya untuk episode OFFLINE (punya berkas video lokal) dan bila opsi Tampilan menyalakannya.
 * Episode online tidak diberi gambar sama sekali, supaya tidak memenuhi cache.
 */
fun showsEpisodeThumbnail(episode: Episode, showThumbnailOption: Boolean): Boolean =
    showThumbnailOption && episode.localUri != null

/** Bentuk ikon unduh di ujung kanan baris episode. */
enum class DownloadIndicator { START, SPINNER, RING, RING_PAUSED, DONE, FAILED }

fun downloadIndicator(state: EpisodeDownloadState): DownloadIndicator = when (state) {
    EpisodeDownloadState.NONE -> DownloadIndicator.START
    EpisodeDownloadState.QUEUED -> DownloadIndicator.SPINNER
    EpisodeDownloadState.DOWNLOADING -> DownloadIndicator.RING
    EpisodeDownloadState.PAUSED -> DownloadIndicator.RING_PAUSED
    EpisodeDownloadState.MERGING -> DownloadIndicator.SPINNER
    EpisodeDownloadState.COMPLETED -> DownloadIndicator.DONE
    EpisodeDownloadState.FAILED -> DownloadIndicator.FAILED
}

/** Isi menu ikon unduh menurut keadaan. NONE hanya punya START dan langsung dijalankan tanpa menu. */
fun downloadActionsFor(state: EpisodeDownloadState): List<EpisodeDownloadAction> = when (state) {
    EpisodeDownloadState.NONE -> listOf(EpisodeDownloadAction.START)
    EpisodeDownloadState.QUEUED -> listOf(EpisodeDownloadAction.CANCEL)
    EpisodeDownloadState.DOWNLOADING -> listOf(EpisodeDownloadAction.PAUSE, EpisodeDownloadAction.CANCEL)
    EpisodeDownloadState.PAUSED -> listOf(EpisodeDownloadAction.RESUME, EpisodeDownloadAction.CANCEL)
    EpisodeDownloadState.MERGING -> listOf(EpisodeDownloadAction.CANCEL)
    EpisodeDownloadState.COMPLETED -> listOf(EpisodeDownloadAction.DELETE)
    EpisodeDownloadState.FAILED -> listOf(EpisodeDownloadAction.RETRY, EpisodeDownloadAction.CANCEL)
}

/** Persen unduhan sebagai 0f..1f untuk cincin progres. */
fun downloadFraction(episode: Episode): Float = episode.downloadPercent.coerceIn(0, 100) / 100f

/** Ringkasan pilihan di mode pilih; menentukan ikon dan tombol di bilah aksi bawah. */
data class SelectionInfo(
    val count: Int,
    /** Semua yang dipilih sudah ditandai: tombol menjadi "hapus tanda". */
    val allBookmarked: Boolean,
    /** Semua yang dipilih sudah ditonton: tombol menjadi "tandai belum ditonton". */
    val allWatched: Boolean,
    /** Terisi hanya bila tepat satu episode dipilih (tombol tandai sebelumnya dan sesudahnya). */
    val singleId: EpisodeId?,
)

fun selectionInfo(episodes: List<Episode>, selected: Set<EpisodeId>): SelectionInfo {
    val chosen = episodes.filter { it.id in selected }
    return SelectionInfo(
        count = chosen.size,
        allBookmarked = chosen.isNotEmpty() && chosen.all { it.isBookmarked },
        allWatched = chosen.isNotEmpty() && chosen.all { it.isWatched },
        singleId = chosen.singleOrNull()?.id,
    )
}

fun toggleSelection(selected: Set<EpisodeId>, id: EpisodeId): Set<EpisodeId> =
    if (id in selected) selected - id else selected + id

fun selectionOfAll(episodes: List<Episode>): Set<EpisodeId> =
    episodes.mapTo(LinkedHashSet()) { it.id }

fun invertedSelection(episodes: List<Episode>, selected: Set<EpisodeId>): Set<EpisodeId> =
    episodes.filter { it.id !in selected }.mapTo(LinkedHashSet()) { it.id }

/** Buang pilihan yang episodenya sudah tidak tampil (misalnya tersaring). */
fun visibleSelection(selected: Set<EpisodeId>, episodes: List<Episode>): Set<EpisodeId> {
    if (selected.isEmpty()) return selected
    val visible = episodes.mapTo(HashSet()) { it.id }
    return selected.filterTo(LinkedHashSet()) { it in visible }
}
