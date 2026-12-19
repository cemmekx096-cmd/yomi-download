// app/src/main/java/id/yomi/app/stats/StatsStore.kt
package id.yomi.app.stats

import id.yomi.app.contract.AppStats
import id.yomi.app.contract.StatsRepository
import id.yomi.app.download.db.dao.DownloadTaskDao
import id.yomi.app.library.db.dao.LibraryDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Statistik hidup: dihitung ulang tiap pustaka atau daftar unduhan berubah. Aturan hitung ada di [StatsCalculator]. */
class StatsStore(
    private val library: LibraryDao,
    private val downloads: DownloadTaskDao,
) : StatsRepository {
    override fun stats(): Flow<AppStats> =
        combine(library.observeStatsRows(), downloads.observeStatsRows()) { series, tasks ->
            StatsCalculator.compute(series, tasks)
        }
}
