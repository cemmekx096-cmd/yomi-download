// app/src/main/java/id/yomi/app/download/link/EpisodeLinkSource.kt
package id.yomi.app.download.link

import android.util.Log
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import id.yomi.app.download.db.entity.DownloadTaskEntity
import id.yomi.app.download.http.LinkInfo
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.download.manager.LinkSource
import id.yomi.app.player.EpisodeResolver

/**
 * Meminta link baru ke extension untuk tugas yang linknya kedaluwarsa (401/403/410). Hanya tugas
 * dari episode sumber (id berbentuk "kunci/url") yang bisa diperbarui; tugas tempelan dari layar uji
 * dikembalikan null. Kualitas yang sama dengan unduhan awal dipilih lagi bila masih ada.
 * Lapisan Android tipis; aturan pemilihan ada di PlayPicker yang teruji.
 */
class EpisodeLinkSource(
    private val sources: () -> List<AnimeHttpSource>,
    private val clock: () -> Long = System::currentTimeMillis,
) : LinkSource {

    private val cache = LinkRefreshCache<LinkInfo>(ttlMs = CACHE_MS, clock = clock)

    override suspend fun refresh(task: DownloadTaskEntity): LinkInfo? {
        val (sourceKey, episodeRef) = EpisodeKey.parse(task.episodeId) ?: return null
        val source = sources().firstOrNull { EpisodeKey.sourceKey(it.name) == sourceKey } ?: return null
        return cache.get(task.episodeId) {
            val episode = SEpisode.create().apply {
                url = episodeRef
                name = task.episodeTitle.orEmpty()
            }
            val result = EpisodeResolver(source).resolve(episode, task.seriesTitle, wantedQuality = task.videoVariantId)
            result.fold(
                onSuccess = { LinkInfo(it.source.uri, it.source.headers) },
                onFailure = {
                    Log.w(TAG, "refresh link gagal untuk ${task.episodeId}: ${it.message}")
                    null
                },
            ).also { if (it != null) Log.i(TAG, "link baru untuk ${task.episodeId}") }
        }
    }

    private companion object {
        const val TAG = "YomiDownload"
        const val CACHE_MS = 15_000L
    }
}
