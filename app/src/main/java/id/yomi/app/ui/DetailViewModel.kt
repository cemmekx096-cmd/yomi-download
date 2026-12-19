package id.yomi.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import id.yomi.app.App
import id.yomi.app.Sources
import id.yomi.app.download.manager.EpisodeDownloadInput
import id.yomi.app.download.manager.EpisodeKey
import id.yomi.app.download.manager.EpisodeTaskBuilder
import id.yomi.app.contract.SeriesId
import id.yomi.app.download.tracks.LocalTrackFiles
import id.yomi.app.library.DetailProgress
import id.yomi.app.library.ResumeInfo
import id.yomi.app.library.SeriesIds
import id.yomi.app.library.db.entity.LibraryEpisodeEntity
import id.yomi.app.library.SourceAnimeData
import id.yomi.app.library.SourceEpisodeData
import id.yomi.app.library.SourceSeriesMapper
import id.yomi.app.player.EpisodeResolver
import id.yomi.app.player.PrefsQualityStore
import id.yomi.app.player.PrefsWatchStore
import id.yomi.app.player.WatchProgress
import id.yomi.app.player.QualityChoice
import id.yomi.app.player.QualityMenu
import id.yomi.app.player.QualityOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.launch

class DetailViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {

    private val source = Sources.byKey(handle.get<String>("source").orEmpty()) ?: Sources.default
    private val animeId: String = checkNotNull(handle["id"])

    var detail by mutableStateOf<SAnime?>(null)
        private set
    var episodes by mutableStateOf<List<SEpisode>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val resolver = EpisodeResolver(source)

    private val seriesId = SeriesId(SeriesIds.of(EpisodeKey.sourceKey(source.name), animeId))
    private val library get() = getApplication<App>().library

    /** Apakah anime ini disukai (mengikuti database pustaka). */
    var isFavorite by mutableStateOf(false)
        private set

    /** Tombol suka aktif setelah detail anime tersimpan di pustaka. */
    var canFavorite by mutableStateOf(false)
        private set

    fun toggleFavorite() {
        if (!canFavorite) return
        val target = !isFavorite
        viewModelScope.launch {
            try {
                if (!library.setFavorite(seriesId, target)) playError = "Anime belum tersimpan di pustaka."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                playError = "Gagal mengubah Disukai: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    /** Url episode yang sedang diminta link videonya, null bila tidak ada. */
    var resolvingUrl by mutableStateOf<String?>(null)
        private set
    var playError by mutableStateOf<String?>(null)
        private set

    /** Url episode yang sudah dimasukkan ke antrean unduhan selama layar ini hidup. */
    var queuedUrls by mutableStateOf<Set<String>>(emptySet())
        private set

    init {
        viewModelScope.launch {
            try {
                library.isFavorite(seriesId).collect { isFavorite = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiLibrary", "Gagal membaca status Disukai: $e")
            }
        }
        viewModelScope.launch {
            try {
                library.observeEpisodes(seriesId).collect(::onLibraryEpisodes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("YomiLibrary", "Gagal membaca episode dari pustaka: $e")
            }
        }
        load()
    }

    /** Tujuan permintaan: diputar atau diunduh. */
    enum class Purpose { PLAY, DOWNLOAD }

    /** Pilihan penyedia + resolusi yang menunggu dipilih pengguna. */
    class PendingChoice(
        val episode: SEpisode,
        val purpose: Purpose,
        val options: List<QualityOption>,
        val recommended: QualityOption?,
        val onReady: ((PlayRequest.Stream) -> Unit)?,
    )

    var pendingChoice by mutableStateOf<PendingChoice?>(null)
        private set

    private val qualityStore = PrefsQualityStore(app)
    private val watchStore = PrefsWatchStore(app)

    /** Catatan tontonan per url episode (hanya yang punya catatan). */
    var progress by mutableStateOf<Map<String, WatchProgress>>(emptyMap())
        private set

    /** Membaca ulang catatan tontonan; dipanggil saat layar kembali tampil dan setelah daftar episode dimuat. */
    fun refreshProgress() {
        // Pustaka sudah punya baris episode: ia yang jadi sumber (diperbarui otomatis). Catatan lama hanya cadangan.
        if (libraryRows.isNotEmpty()) return
        val sourceKey = EpisodeKey.sourceKey(source.name)
        progress = episodes.mapNotNull { e ->
            watchStore.get("ep:" + EpisodeKey.compose(sourceKey, e.url))?.let { e.url to it }
        }.toMap()
    }

    private var libraryRows: List<LibraryEpisodeEntity> = emptyList()

    /** Tombol lanjut nonton; null bila belum ada episode tersimpan di pustaka. */
    var resume by mutableStateOf<ResumeInfo?>(null)
        private set

    private fun onLibraryEpisodes(rows: List<LibraryEpisodeEntity>) {
        libraryRows = rows
        if (rows.isEmpty()) {
            resume = null
            return
        }
        val key = EpisodeKey.sourceKey(source.name)
        progress = DetailProgress.byUrl(rows, key)
        resume = DetailProgress.resume(rows, key)
    }

    /** Memutar episode tujuan tombol lanjut nonton. */
    fun playResume(onReady: (PlayRequest.Stream) -> Unit) {
        val target = resume ?: return
        val episode = episodes.firstOrNull { it.url == target.episodeUrl } ?: return
        play(episode, onReady)
    }

    /** Meminta link video episode lalu memasukkannya ke antrean unduhan. */
    fun download(episode: SEpisode) = start(episode, Purpose.DOWNLOAD, null)

    /** Meminta link video episode lalu memanggil [onReady]. Satu permintaan sekali waktu. */
    fun play(episode: SEpisode, onReady: (PlayRequest.Stream) -> Unit) = start(episode, Purpose.PLAY, onReady)

    /** Pengguna memilih satu baris dari daftar. */
    fun choose(option: QualityOption) {
        val p = pendingChoice ?: return
        pendingChoice = null
        qualityStore.put(QualityChoice.of(option))
        proceed(p.episode, p.purpose, option, p.onReady)
    }

    fun dismissChoice() {
        pendingChoice = null
    }

    /** Langkah 1: minta daftar pilihan. Satu pilihan langsung dipakai; lebih dari satu ditanyakan. */
    private fun start(episode: SEpisode, purpose: Purpose, onReady: ((PlayRequest.Stream) -> Unit)?) {
        if (resolvingUrl != null) return
        resolvingUrl = episode.url
        playError = null
        viewModelScope.launch {
            try {
                val options = resolver.options(episode).getOrElse {
                    playError = it.message
                    return@launch
                }
                if (options.size == 1) {
                    proceedNow(episode, purpose, options.first(), onReady)
                } else {
                    pendingChoice = PendingChoice(
                        episode, purpose, options, QualityMenu.recommend(options, qualityStore.get()), onReady,
                    )
                }
            } finally {
                resolvingUrl = null
            }
        }
    }

    /** Langkah 2 setelah pengguna memilih. */
    private fun proceed(episode: SEpisode, purpose: Purpose, option: QualityOption, onReady: ((PlayRequest.Stream) -> Unit)?) {
        if (resolvingUrl != null) return
        resolvingUrl = episode.url
        viewModelScope.launch {
            try {
                proceedNow(episode, purpose, option, onReady)
            } finally {
                resolvingUrl = null
            }
        }
    }

    private suspend fun proceedNow(
        episode: SEpisode,
        purpose: Purpose,
        option: QualityOption,
        onReady: ((PlayRequest.Stream) -> Unit)?,
    ) {
        val resolved = resolver.resolved(option, episode, detail?.title.orEmpty())
        val episodeKey = EpisodeKey.compose(EpisodeKey.sourceKey(source.name), episode.url)
        if (purpose == Purpose.PLAY) {
            onReady?.invoke(PlayRequest.Stream(resolved.source, resolved.title, "ep:$episodeKey"))
            return
        }
        val subtitle = resolved.subtitleUrl?.let { raw ->
            withContext(Dispatchers.IO) {
                LocalTrackFiles.stage(
                    raw, episodeKey,
                    EpisodeTaskBuilder.subtitleExtension(raw),
                    File(getApplication<App>().filesDir, "sub_staging"),
                )
            }
        }
        val input = EpisodeDownloadInput(
            sourceKey = EpisodeKey.sourceKey(source.name),
            sourceName = source.name,
            seriesRef = animeId,
            seriesTitle = detail?.title.orEmpty(),
            coverUrl = detail?.thumbnail_url,
            episodeRef = episode.url,
            episodeName = episode.name,
            episodeNumber = episode.episode_number.takeIf { it > 0f },
            mediaUrl = resolved.source.uri,
            headers = resolved.source.headers,
            kind = resolved.source.kind,
            quality = resolved.quality,
            subtitleUrl = subtitle,
            recordInHistory = !getApplication<App>().settings.settings.value.incognito,
        )
        try {
            getApplication<App>().engine.add(EpisodeTaskBuilder.build(input))
            queuedUrls = queuedUrls + episode.url
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            playError = "Gagal menambah unduhan: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    /** Menyimpan detail ke pustaka. Gagal menyimpan tidak membuat halaman gagal; hanya tombol suka yang mati. */
    private suspend fun saveToLibrary() {
        val d = detail ?: return
        try {
            val data = SourceAnimeData(
                url = animeId,
                title = d.title,
                thumbnailUrl = d.thumbnail_url,
                description = d.description,
                genre = d.genre,
                status = d.status,
            )
            library.saveFromSource(
                SourceSeriesMapper.toInfo(EpisodeKey.sourceKey(source.name), data, episodes.size),
                source.name,
            )
            canFavorite = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("YomiLibrary", "Gagal menyimpan ke pustaka: $e")
            return
        }
        syncEpisodesToLibrary()
    }

    /** Menyimpan daftar episode ke pustaka; catatan tontonan lama ikut dipindahkan sekali. Gagal hanya dicatat. */
    private suspend fun syncEpisodesToLibrary() {
        try {
            val sourceKey = EpisodeKey.sourceKey(source.name)
            val data = episodes.map { SourceEpisodeData(it.url, it.name, it.episode_number, it.date_upload) }
            library.syncEpisodes(seriesId, sourceKey, data) { id -> watchStore.get("ep:$id") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("YomiLibrary", "Gagal menyimpan episode ke pustaka: $e")
        }
    }

    fun load() {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val seed = SAnime.create().apply {
                    url = animeId
                    title = ""
                }
                coroutineScope {
                    val d = async { source.getAnimeDetails(seed) }
                    val e = async { source.getEpisodeList(seed) }
                    detail = d.await()
                    episodes = e.await()
                    refreshProgress()
                }
                Sources.health.recordSuccess(EpisodeKey.sourceKey(source.name))
                saveToLibrary()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
                Sources.health.recordFailure(EpisodeKey.sourceKey(source.name), error ?: "galat")
            } finally {
                loading = false
            }
        }
    }
}
