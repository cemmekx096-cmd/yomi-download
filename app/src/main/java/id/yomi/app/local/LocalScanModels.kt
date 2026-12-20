// app/src/main/java/id/yomi/app/local/LocalScanModels.kt
package id.yomi.app.local

/** Satu file hasil pindai folder (video, gambar sampul, atau lainnya). */
data class ScannedFile(
    val name: String,
    /** Alamat file yang bisa dibuka pemutar (content://...). */
    val uri: String,
    val modifiedAtMillis: Long = 0L,
)

/** Satu subfolder di bawah folder utama: dianggap satu anime. */
data class ScannedFolder(
    val name: String,
    val files: List<ScannedFile>,
)

/** Satu episode lokal yang siap disimpan. */
data class LocalEpisodeData(
    val episodeId: String,
    val uri: String,
    val title: String,
    val number: Float,
    val sortIndex: Int,
    val modifiedAtMillis: Long,
)

/** Satu anime lokal yang siap disimpan. */
data class LocalSeriesData(
    val seriesId: String,
    val title: String,
    val coverUri: String?,
    val episodes: List<LocalEpisodeData>,
)

/** Ringkasan satu kali sinkron folder lokal ke pustaka. */
data class LocalSyncResult(
    val series: Int,
    val episodes: Int,
    val removedSeries: Int,
)
