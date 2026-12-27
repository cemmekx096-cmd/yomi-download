// app/src/main/java/id/yomi/app/adapter/EpisodeEnqueuer.kt
package id.yomi.app.adapter

import android.util.Log
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.yomi.app.Sources
import id.yomi.app.contract.DownloadOptions
import id.yomi.app.contract.DownloadRequest
import id.yomi.app.contract.DownloadSettings
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.FileFormat
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.download.DownloadEngine
import id.yomi.app.download.manager.EpisodeDownloadInput
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.download.manager.EpisodeTaskBuilder
import id.yomi.app.download.tracks.LocalTrackFiles
import id.yomi.app.library.LibraryStore
import id.yomi.app.player.EpisodeResolver
import id.yomi.app.player.QualityOption
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bagian DownloadManager yang meminta link ke sumber: dipisah supaya [DownloadAdapter] tetap tipis. */
interface DownloadSetup {
    suspend fun options(episodeId: EpisodeId): DownloadOptions
    suspend fun enqueue(requests: List<DownloadRequest>): List<TaskId>
}

/** Sebagian episode berhasil ditambahkan dan sebagian gagal. [added] sudah masuk antrean. */
class EnqueueFailedException(val added: List<TaskId>, val failures: List<String>) :
    Exception(DownloadChoices.summary(added.size, failures))

/**
 * Meminta link video tiap episode ke sumbernya lalu memasukkannya ke antrean unduhan. Satu episode
 * demi satu episode (sumber bisa membatasi permintaan). Aturan memilih kualitas ada di [DownloadChoices].
 * Subtitle yang ditawarkan sumber untuk video terpilih ikut diunduh otomatis; audio terpisah dan format
 * keluaran belum dipilih pengguna (hasil gabungan ffmpeg selalu .mkv).
 */
class EpisodeEnqueuer(
    private val engine: DownloadEngine,
    private val library: LibraryStore,
    private val stagingDir: File,
    private val incognito: () -> Boolean,
    /** Pengaturan unduhan sekarang, dibaca saat dipakai (untuk pilihan Otomatis). */
    private val preferences: () -> DownloadSettings,
) : DownloadSetup {

    private class Target(val sourceKey: String, val ref: String, val episode: SEpisode, val seriesRef: String, val seriesTitle: String, val cover: String?)

    override suspend fun options(episodeId: EpisodeId): DownloadOptions {
        val target = target(episodeId.value)
        val options = EpisodeResolver(Sources.byKey(target.sourceKey) ?: error("Sumber ${target.sourceKey} tidak tersedia."))
            .options(target.episode).getOrThrow()
        return DownloadOptions(
            qualities = DownloadChoices.variants(options),
            audios = emptyList(),
            subtitles = emptyList(),
            formats = listOf(FileFormat.AUTO),
            isAdaptive = false,
        )
    }

    override suspend fun enqueue(requests: List<DownloadRequest>): List<TaskId> {
        val added = ArrayList<TaskId>()
        val failures = ArrayList<String>()
        for (request in requests) {
            try {
                added += add(request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "gagal menambah ${request.episodeId.value}: ${e.message}", e)
                failures += "${request.episodeId.value.substringAfterLast('/')}: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        if (failures.isNotEmpty()) throw EnqueueFailedException(added, failures)
        return added
    }

    private suspend fun add(request: DownloadRequest): TaskId {
        val target = target(request.episodeId.value)
        val source = Sources.byKey(target.sourceKey) ?: error("Sumber ${target.sourceKey} tidak tersedia.")
        val resolver = EpisodeResolver(source)
        val options: List<QualityOption> = resolver.options(target.episode).getOrThrow()
        val option = (
            if (request.videoVariantId == null) {
                val p = preferences()
                DownloadChoices.pickAuto(options, p.preferredHeight, p.preferredProviders, p.defaultQuality)
            } else {
                DownloadChoices.pick(options, request.videoVariantId)
            }
            ) ?: error("Sumber tidak memberi link video.")
        val resolved = resolver.resolved(option, target.episode, target.seriesTitle)
        val episodeKey = EpisodeKey.compose(target.sourceKey, target.ref)
        val subtitle = resolved.subtitleUrl?.let { raw ->
            withContext(Dispatchers.IO) {
                LocalTrackFiles.stage(raw, episodeKey, EpisodeTaskBuilder.subtitleExtension(raw), stagingDir)
            }
        }
        val input = EpisodeDownloadInput(
            sourceKey = target.sourceKey,
            sourceName = source.name,
            seriesRef = target.seriesRef,
            seriesTitle = target.seriesTitle,
            coverUrl = target.cover,
            episodeRef = target.ref,
            episodeName = target.episode.name,
            episodeNumber = target.episode.episode_number.takeIf { it > 0f },
            mediaUrl = resolved.source.uri,
            headers = resolved.source.headers,
            kind = resolved.source.kind,
            quality = resolved.quality,
            subtitleUrl = subtitle,
            recordInHistory = !incognito(),
        )
        val id = engine.add(EpisodeTaskBuilder.build(input))
        return TaskId(id.toString())
    }

    /** Mengenali episode dari id pustaka/unduhan dan mengambil judul serta sampul dari pustaka. */
    private suspend fun target(episodeId: String): Target {
        val (sourceKey, ref) = EpisodeKey.parse(episodeId) ?: error("Id episode tidak dikenali.")
        val row = library.episodeRow(episodeId)
        val series = row?.let { library.seriesRow(SeriesId(it.seriesId)) }
        val seriesRef = series?.let { id.yomi.app.library.SeriesIds.parse(it.seriesId)?.second }.orEmpty()
        val episode = SEpisode.create().apply {
            url = ref
            name = PlayDecision.episodeName(row?.title, row?.number ?: 0f)
            episode_number = row?.number ?: -1f
        }
        return Target(sourceKey, ref, episode, seriesRef, series?.title.orEmpty(), series?.coverUrl)
    }

    private companion object {
        const val TAG = "YomiEnqueue"
    }
}
