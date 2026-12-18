// app/src/main/java/id/yomi/app/library/UpdateModels.kt
package id.yomi.app.library

/** Satu episode baru (isNew) milik anime yang disukai; hasil query tab Diperbarui. */
data class UpdateRow(
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val episodeId: String,
    val number: Float,
    val firstSeenAtMillis: Long,
)

/** Satu entri tab Diperbarui: satu anime pada satu hari, dengan jumlah episode barunya. */
data class UpdateItem(
    val seriesId: String,
    val title: String,
    val coverUrl: String?,
    val newCount: Int,
    /** Nomor episode baru yang paling besar. */
    val latestNumber: Float,
    /** Kapan episode baru terakhir ditemukan. */
    val foundAtMillis: Long,
)

/** Hasil satu putaran cek episode baru. */
data class UpdateReport(
    /** Anime yang berhasil diperiksa. */
    val checked: Int = 0,
    /** Episode baru yang ditemukan. */
    val newEpisodes: Int = 0,
    /** Anime yang gagal diperiksa (galat sumber). */
    val failed: Int = 0,
    /** Anime yang dilewati (sumber nonaktif/tidak dikenal, id rusak, atau sumber sedang bermasalah). */
    val skipped: Int = 0,
) {
    operator fun plus(other: UpdateReport) = UpdateReport(
        checked + other.checked,
        newEpisodes + other.newEpisodes,
        failed + other.failed,
        skipped + other.skipped,
    )
}
