// app/src/main/java/id/yomi/app/library/LibraryRefresher.kt
package id.yomi.app.library

import android.util.Log
import eu.kanade.tachiyomi.animesource.model.SAnime
import id.yomi.app.Sources
import id.yomi.app.contract.SeriesId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Menyambung [UpdateChecker] ke dunia nyata: daftar disukai dari pustaka, sumber dari [Sources],
 * dan penyimpanan episode lewat [LibraryStore]. Tipis; aturan ada di [UpdateChecker] yang sudah dites.
 * Dibuat sekali di App dan dipakai bersama oleh layar Diperbarui dan [id.yomi.app.work.UpdateWorker].
 */
class LibraryRefresher(private val library: LibraryStore) {

    private val gateway = object : UpdateGateway {
        override suspend fun favoriteSeriesIds(): List<String> = library.favoriteIds()

        override fun isSourceAvailable(sourceKey: String): Boolean =
            Sources.byKey(sourceKey) != null && sourceKey !in Sources.disabled.value

        override suspend fun fetchAndSync(seriesId: String, sourceKey: String, ref: String): Int {
            val source = Sources.byKey(sourceKey) ?: error("Sumber $sourceKey tidak dikenal")
            val seed = SAnime.create().apply {
                url = ref
                title = ""
            }
            val episodes = withContext(Dispatchers.IO) { source.getEpisodeList(seed) }
            val data = episodes.map { SourceEpisodeData(it.url, it.name, it.episode_number, it.date_upload) }
            // Anime favorit pasti sudah tersimpan, dan catatan lama sudah dipindahkan saat pertama dibuka.
            val added = library.syncEpisodes(SeriesId(seriesId), sourceKey, data) { null }
            if (added > 0) Log.i(TAG, "$seriesId: $added episode baru")
            return added
        }
    }

    private val checker = UpdateChecker(gateway, Sources.health)

    /** Memeriksa semua anime disukai. Null bila pemeriksaan lain sedang berjalan. */
    suspend fun checkAll(): UpdateReport? {
        val report = checker.runIfIdle()
        Log.i(TAG, "Cek episode baru: ${report ?: "sudah berjalan"}")
        return report
    }

    private companion object {
        const val TAG = "YomiUpdates"
    }
}
