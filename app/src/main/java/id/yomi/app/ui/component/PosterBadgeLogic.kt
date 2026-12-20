package id.yomi.app.ui.component

import id.yomi.app.contract.PosterBadges

/** Lencana yang benar-benar ditampilkan di satu poster. Murni, supaya aturan tampilnya bisa dites. */
data class PosterBadgeSpec(
    /** Hati di kiri atas. */
    val heart: Boolean,
    /** Angka episode baru di kanan atas. Null = sembunyikan. */
    val newCount: Int?,
    /** Persentase ditonton di kanan bawah. Null = sembunyikan. */
    val percent: Int?,
    /** Centang di kanan bawah, menggantikan persentase. */
    val completed: Boolean,
) {
    val isEmpty: Boolean
        get() = !heart && newCount == null && percent == null && !completed
}

/**
 * Aturan dari serah terima: hati hanya di layar sumber ([showHeart]), angka hanya bila ada episode baru,
 * persentase disembunyikan bila 0 dan diganti centang bila 100.
 */
fun posterBadgeSpec(
    badges: PosterBadges,
    showHeart: Boolean,
    showNewEpisodeBadge: Boolean = true,
): PosterBadgeSpec {
    val completed = badges.isCompleted || badges.watchedPercent >= 100
    return PosterBadgeSpec(
        heart = showHeart && badges.isFavorite,
        newCount = if (showNewEpisodeBadge && badges.newEpisodeCount > 0) badges.newEpisodeCount else null,
        percent = if (!completed && badges.watchedPercent > 0) badges.watchedPercent else null,
        completed = completed,
    )
}
