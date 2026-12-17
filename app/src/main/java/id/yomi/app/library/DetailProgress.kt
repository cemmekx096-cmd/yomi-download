// app/src/main/java/id/yomi/app/library/DetailProgress.kt
package id.yomi.app.library

import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.ResumeLabel
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.player.ClockFormat
import id.yomi.app.player.WatchProgress

/** Tombol lanjut nonton di halaman anime: episode tujuan (id pustaka) dan tulisannya. */
data class ResumeInfo(val episodeId: String, val episodeUrl: String, val text: String)

/** Mengubah baris episode pustaka menjadi bahan tampilan halaman anime. Murni. */
object DetailProgress {

    /** Catatan tontonan per url episode; hanya episode yang pernah disentuh (ditonton atau punya posisi). */
    fun byUrl(rows: List<LibraryEpisodeEntity>, sourceKey: String): Map<String, WatchProgress> {
        val out = LinkedHashMap<String, WatchProgress>()
        for (e in rows) {
            if (!e.watched && e.positionMs <= 0L && e.lastWatchedAtMillis == 0L) continue
            val url = urlOf(e.episodeId, sourceKey) ?: continue
            out[url] = WatchProgress(e.positionMs, e.durationMs ?: 0L, e.lastWatchedAtMillis, e.watched)
        }
        return out
    }

    /** Url episode dari id pustaka; null bila id bukan milik sumber ini. */
    fun urlOf(episodeId: String, sourceKey: String): String? {
        val (key, url) = EpisodeKey.parse(episodeId) ?: return null
        return if (key == sourceKey) url else null
    }

    /** Tombol lanjut nonton; null bila tidak ada episode. */
    fun resume(rows: List<LibraryEpisodeEntity>, sourceKey: String): ResumeInfo? {
        val usable = rows.filter { urlOf(it.episodeId, sourceKey) != null }
        val target = ResumeTargetCalculator.calculate(
            usable.map { EpisodeProgress(EpisodeId(it.episodeId), it.number, it.watched, it.positionMs, it.lastWatchedAtMillis) },
        )
        val id = target.episodeId?.value ?: return null
        val row = usable.first { it.episodeId == id }
        val url = urlOf(id, sourceKey) ?: return null
        val number = formatNumber(row.number)
        val text = when (target.label) {
            ResumeLabel.START -> "Mulai Episode $number"
            ResumeLabel.CONTINUE ->
                if (target.positionMs > 0L) "Lanjut Episode $number · ${ClockFormat.format(target.positionMs)}"
                else "Lanjut Episode $number"
            ResumeLabel.REWATCH -> "Tonton ulang Episode $number"
        }
        return ResumeInfo(id, url, text)
    }

    /** 5.0 menjadi "5", 3.5 tetap "3.5". */
    fun formatNumber(n: Float): String =
        if (n == Math.floor(n.toDouble()).toFloat()) n.toLong().toString() else n.toString()
}
