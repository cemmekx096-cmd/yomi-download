// app/src/main/java/id/yomi/app/library/PosterBadgeCalculator.kt
package id.yomi.app.library

import id.yomi.app.contract.PosterBadges

/**
 * Menghitung lencana poster sesuai README kontrak: persentase dibulatkan ke bawah, jumlah episode baru
 * hanya untuk anime yang disukai (dan bila pengaturan lencana aktif). Murni.
 */
object PosterBadgeCalculator {

    fun calculate(
        isFavorite: Boolean,
        totalEpisodes: Int,
        watchedEpisodes: Int,
        newEpisodes: Int,
        downloadedEpisodes: Int,
        showNewEpisodeBadge: Boolean,
    ): PosterBadges {
        val total = totalEpisodes.coerceAtLeast(0)
        val watched = watchedEpisodes.coerceIn(0, if (total > 0) total else 0)
        val percent = if (total == 0) 0 else watched * 100 / total
        return PosterBadges(
            isFavorite = isFavorite,
            newEpisodeCount = if (isFavorite && showNewEpisodeBadge) newEpisodes.coerceAtLeast(0) else 0,
            watchedPercent = percent,
            isCompleted = total > 0 && watched >= total,
            downloadedEpisodeCount = downloadedEpisodes.coerceAtLeast(0),
        )
    }
}
