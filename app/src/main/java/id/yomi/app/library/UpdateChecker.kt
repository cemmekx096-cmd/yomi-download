// app/src/main/java/id/yomi/app/library/UpdateChecker.kt
package id.yomi.app.library

import id.yomi.app.sources.SourceGuard
import id.yomi.app.sources.SourceHealthTracker
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex

/**
 * Memeriksa episode baru untuk semua anime yang disukai. Aturan:
 * - Tiap sumber diperiksa berurutan (sopan ke situs); antar sumber berjalan bersamaan.
 * - Galat satu anime dicatat ke kesehatan sumber dan tidak menghentikan anime lain.
 * - Bila sebuah sumber gagal [maxConsecutiveFailures] kali beruntun, sisa anime sumber itu dilewati.
 * - Hanya satu putaran berjalan sekali waktu; [runIfIdle] mengembalikan null bila sedang berjalan.
 */
class UpdateChecker(
    private val gateway: UpdateGateway,
    private val health: SourceHealthTracker,
    private val maxConsecutiveFailures: Int = 3,
) {
    private val lock = Mutex()

    /** Menjalankan satu putaran; null bila putaran lain masih berjalan. */
    suspend fun runIfIdle(): UpdateReport? {
        if (!lock.tryLock()) return null
        try {
            return run()
        } finally {
            lock.unlock()
        }
    }

    private suspend fun run(): UpdateReport = coroutineScope {
        var skipped = 0
        val bySource = LinkedHashMap<String, MutableList<Pair<String, String>>>()
        for (id in gateway.favoriteSeriesIds()) {
            val parsed = SeriesIds.parse(id)
            if (parsed == null || !gateway.isSourceAvailable(parsed.first)) {
                skipped++
                continue
            }
            bySource.getOrPut(parsed.first) { ArrayList() }.add(id to parsed.second)
        }
        val reports = bySource.map { (sourceKey, list) -> async { checkSource(sourceKey, list) } }.awaitAll()
        reports.fold(UpdateReport(skipped = skipped)) { acc, r -> acc + r }
    }

    private suspend fun checkSource(sourceKey: String, list: List<Pair<String, String>>): UpdateReport {
        var checked = 0
        var newEpisodes = 0
        var failed = 0
        var skipped = 0
        var streak = 0
        for ((seriesId, ref) in list) {
            if (streak >= maxConsecutiveFailures) {
                skipped++
                continue
            }
            SourceGuard.run(sourceKey, health) { gateway.fetchAndSync(seriesId, sourceKey, ref) }
                .onSuccess {
                    streak = 0
                    checked++
                    newEpisodes += it
                }
                .onFailure {
                    streak++
                    failed++
                }
        }
        return UpdateReport(checked, newEpisodes, failed, skipped)
    }
}
