// app/src/main/java/id/yomi/app/player/EpisodeResolver.kt
package id.yomi.app.player

import android.util.Log
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource

/** Hasil mengubah sebuah episode menjadi sesuatu yang bisa diputar. */
data class ResolvedEpisode(
    val source: PlayerSource,
    val title: String,
    /** Jumlah subtitle yang ditawarkan sumber (belum dipakai pemutar; menunggu tahap subtitle). */
    val subtitleCount: Int,
    /** Label kualitas video terpilih, contoh "720p" atau nama server. */
    val quality: String,
    /** Link subtitle pertama yang ditawarkan video terpilih (bisa file:// dari extension), atau null. */
    val subtitleUrl: String? = null,
)

/**
 * Meminta daftar video episode ke sumber lalu memilih satu lewat [PlayPicker]. Lapisan Android tipis;
 * pemilihan dan penggabungan header ada di objek murni yang sudah teruji.
 */
class EpisodeResolver(private val source: AnimeHttpSource) {

    /** Gagal (jaringan, sumber kosong) dikembalikan sebagai Result.failure dengan pesan siap tampil. */
    suspend fun resolve(
        episode: SEpisode,
        seriesTitle: String,
        wantedQuality: String? = null,
    ): Result<ResolvedEpisode> {
        val videos = try {
            source.getVideoList(episode)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "getVideoList gagal: ${e.message}", e)
            return Result.failure(IllegalStateException("Gagal meminta link video: ${e.message ?: e.javaClass.simpleName}"))
        }
        val sourceHeaders = source.headers.associate { it.first to it.second }
        val candidates = videos.map { v ->
            val own = v.headers?.associate { it.first to it.second }.orEmpty()
            PlayCandidate(v.quality, v.videoUrl ?: v.url, HeaderMerge.merge(sourceHeaders, own))
        }
        val picked = PlayPicker.pickQuality(candidates, wantedQuality)
            ?: return Result.failure(IllegalStateException("Sumber tidak memberi link video untuk episode ini."))
        val subTracks = videos.firstOrNull { (it.videoUrl ?: it.url) == picked.url }?.subtitleTracks.orEmpty()
        val subs = subTracks.size
        Log.i(TAG, "episode ${episode.url}: ${videos.size} video, dipilih ${picked.quality}, subtitle=$subs")
        val title = listOf(seriesTitle, episode.name).filter { it.isNotBlank() }.joinToString(" - ")
        return Result.success(ResolvedEpisode(streamingWithSubtitle(picked, subTracks.firstOrNull()?.url), title, subs, picked.quality, subTracks.firstOrNull()?.url))
    }

    private fun streamingWithSubtitle(picked: PlayCandidate, subtitleUrl: String?): PlayerSource {
        val base = PlayerSources.streaming(picked.url, picked.headers)
        val url = subtitleUrl?.trim().orEmpty()
        if (url.isEmpty()) return base
        return base.copy(subtitles = listOf(SubtitleSource(url, SubtitleSidecars.mimeOfName(url))))
    }

    private companion object {
        const val TAG = "YomiPlayer"
    }
}
