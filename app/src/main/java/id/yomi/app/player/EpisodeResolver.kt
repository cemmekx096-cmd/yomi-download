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

    /** Semua pilihan video episode sebagai kandidat (urutan dari sumber). Gagal: Result.failure berpesan siap tampil. */
    private suspend fun candidates(episode: SEpisode): Result<List<PlayCandidate>> {
        val videos = try {
            source.getVideoList(episode)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "getVideoList gagal: ${e.message}", e)
            return Result.failure(IllegalStateException("Gagal meminta link video: ${e.message ?: e.javaClass.simpleName}"))
        }
        val sourceHeaders = source.headers.associate { it.first to it.second }
        val list = videos.map { v ->
            val own = v.headers?.associate { it.first to it.second }.orEmpty()
            PlayCandidate(
                quality = v.quality,
                url = v.videoUrl ?: v.url,
                headers = HeaderMerge.merge(sourceHeaders, own),
                subtitleUrl = v.subtitleTracks.firstOrNull()?.url,
            )
        }
        Log.i(TAG, "episode ${episode.url}: ${list.size} video, subtitle=${list.count { it.subtitleUrl != null }}")
        if (list.none { it.url.isNotBlank() }) {
            return Result.failure(IllegalStateException("Sumber tidak memberi link video untuk episode ini."))
        }
        return Result.success(list)
    }

    /** Daftar pilihan penyedia + resolusi untuk ditampilkan ke pengguna. */
    suspend fun options(episode: SEpisode): Result<List<QualityOption>> =
        candidates(episode).map { QualityMenu.build(it) }

    /** Mengubah pilihan pengguna menjadi sesuatu yang bisa diputar atau diunduh. */
    fun resolved(option: QualityOption, episode: SEpisode, seriesTitle: String): ResolvedEpisode {
        val picked = option.candidate
        val title = listOf(seriesTitle, episode.name).filter { it.isNotBlank() }.joinToString(" - ")
        val subs = if (picked.subtitleUrl != null) 1 else 0
        Log.i(TAG, "episode ${episode.url}: dipilih ${picked.quality}, subtitle=$subs")
        return ResolvedEpisode(streamingWithSubtitle(picked, picked.subtitleUrl), title, subs, picked.quality, picked.subtitleUrl)
    }

    /**
     * Memilih sendiri tanpa bertanya (dipakai memperbarui link): label kualitas yang sama persis lebih
     * dulu, selain itu yang terdekat. Gagal: Result.failure berpesan siap tampil.
     */
    suspend fun resolve(
        episode: SEpisode,
        seriesTitle: String,
        wantedQuality: String? = null,
    ): Result<ResolvedEpisode> {
        val list = candidates(episode).getOrElse { return Result.failure(it) }
        val picked = PlayPicker.pickQuality(list, wantedQuality)
            ?: return Result.failure(IllegalStateException("Sumber tidak memberi link video untuk episode ini."))
        val option = QualityMenu.build(listOf(picked)).firstOrNull()
            ?: QualityOption(null, null, picked.quality, picked)
        return Result.success(resolved(option.copy(candidate = picked), episode, seriesTitle))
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
