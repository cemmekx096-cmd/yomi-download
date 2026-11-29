package id.yomi.app.contract

/** Kelompok item per hari (Riwayat, Diperbarui, Selesai). dayStartMillis = awal hari lokal dalam epoch millis. */
data class DatedGroup<T>(
    val dayStartMillis: Long,
    val items: List<T>,
)

data class PageResult<T>(
    val items: List<T>,
    val page: Int,
    val hasMore: Boolean,
)

enum class ResumeLabel { START, CONTINUE, REWATCH }

/** Target tombol play melayang di halaman anime. episodeId null bila tidak ada episode. */
data class ResumeTarget(
    val episodeId: EpisodeId?,
    val label: ResumeLabel,
    val positionMs: Long,
)
