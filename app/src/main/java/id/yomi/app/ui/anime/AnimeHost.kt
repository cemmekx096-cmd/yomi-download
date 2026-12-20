// path: app/src/main/java/id/yomi/app/ui/anime/AnimeHost.kt
package id.yomi.app.ui.anime

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.R
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.ResumeTarget
import id.yomi.app.contract.Series
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.YomiServices
import id.yomi.app.ui.LocalYomiServices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel tipis untuk satu halaman anime: memetakan `library.observeSeries`, `observeEpisodes`
 * (sesuai [EpisodeListOptions]), `resumeTarget`, dan pilihan episode ke [AnimeUiState]. Aksi tandai,
 * bookmark, dan unduh per episode diteruskan ke LibraryRepository dan DownloadManager.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnimeViewModel(
    private val services: YomiServices,
    private val seriesId: SeriesId,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)

    /** Galat muat ulang atau galat aksi terakhir; dikosongkan saat aksi baru dimulai. */
    private val error = MutableStateFlow<String?>(null)
    private val options = MutableStateFlow(EpisodeListOptions())
    private val selection = MutableStateFlow<Set<EpisodeId>>(emptySet())

    /** Hal yang dihitung dari daftar episode LENGKAP (tanpa filter). */
    private data class Overall(val totalEpisodes: Int, val resume: ResumeTarget?, val titlesVary: Boolean)

    private data class Content(
        val series: Series?,
        val episodes: List<Episode>,
        val options: EpisodeListOptions,
        val overall: Overall,
    )

    // Daftar episode mengikuti opsi Filter, Urutkan, dan Tampilan.
    private val episodes: Flow<List<Episode>> =
        options.flatMapLatest { current -> services.library.observeEpisodes(seriesId, current) }

    // Jumlah episode dan tombol play dihitung dari daftar lengkap, supaya "Episode 16" dan "Lanjut"
    // tidak berubah hanya karena pengguna memasang filter.
    private val overall: Flow<Overall> = services.library.observeEpisodes(seriesId)
        .map { all ->
            Overall(totalEpisodes = all.size, resume = loadResume(), titlesVary = episodeTitlesVary(all))
        }

    private val content: Flow<Content> = combine(
        services.library.observeSeries(seriesId),
        episodes,
        options,
        overall,
    ) { series, list, current, whole ->
        Content(series = series, episodes = list, options = current, overall = whole)
    }

    val uiState: StateFlow<AnimeUiState> = combine(content, refreshing, error, selection) { data, isRefreshing, message, chosen ->
        AnimeUiState(
            series = data.series,
            episodes = data.episodes,
            totalEpisodeCount = data.overall.totalEpisodes,
            episodeTitlesVary = data.overall.titlesVary,
            options = data.options,
            // Pilihan yang episodenya tidak lagi tampil (tersaring) dibuang otomatis.
            selected = visibleSelection(chosen, data.episodes),
            resume = data.overall.resume,
            isRefreshing = isRefreshing,
            error = message,
        )
    }
        .catch { failure -> emit(AnimeUiState(error = failure.message ?: LOAD_ERROR)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AnimeUiState(isLoading = true))

    /** Mengambil ulang detail dan daftar episode dari sumber. Diabaikan bila masih berjalan. */
    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            error.value = null
            try {
                services.library.refresh(seriesId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = e.message ?: REFRESH_ERROR
            } finally {
                refreshing.value = false
            }
        }
    }

    fun toggleFavorite() = runAction {
        val current = uiState.value.series ?: return@runAction
        services.library.setFavorite(seriesId, !current.isFavorite)
    }

    /** Dipakai sheet Filter, Urutkan, dan Tampilan (H1-B3). */
    fun setOptions(newOptions: EpisodeListOptions) {
        options.value = newOptions
    }

    // ---- Mode pilih ----

    fun toggleSelect(id: EpisodeId) {
        selection.update { current -> toggleSelection(current, id) }
    }

    fun selectAll() {
        selection.value = selectionOfAll(uiState.value.episodes)
    }

    fun invertSelection() {
        val state = uiState.value
        selection.value = invertedSelection(state.episodes, state.selected)
    }

    fun clearSelection() {
        selection.value = emptySet()
    }

    // ---- Aksi geser (satu episode) ----

    fun toggleBookmark(id: EpisodeId) = runAction {
        val episode = episodeOf(id) ?: return@runAction
        services.library.setBookmarked(setOf(id), !episode.isBookmarked)
    }

    fun toggleWatched(id: EpisodeId) = runAction {
        val episode = episodeOf(id) ?: return@runAction
        services.library.markWatched(setOf(id), !episode.isWatched)
    }

    // ---- Aksi mode pilih ----

    fun bookmarkSelected(bookmarked: Boolean) {
        val ids = uiState.value.selected
        if (ids.isEmpty()) return
        runAction { services.library.setBookmarked(ids, bookmarked) }
        clearSelection()
    }

    fun markSelectedWatched(watched: Boolean) {
        val ids = uiState.value.selected
        if (ids.isEmpty()) return
        runAction { services.library.markWatched(ids, watched) }
        clearSelection()
    }

    /** Tandai semua episode sebelum atau sesudah satu episode terpilih. */
    fun markAround(before: Boolean) {
        val state = uiState.value
        val id = selectionInfo(state.episodes, state.selected).singleId ?: return
        runAction {
            if (before) {
                services.library.markPreviousWatched(id)
            } else {
                services.library.markFollowingWatched(id)
            }
        }
        clearSelection()
    }

    // ---- Ikon unduh per episode ----

    /**
     * Aksi dari menu ikon unduh. START dibuka oleh penyambung (dialog Unduh, H1-B4) dan tidak sampai di sini.
     * DownloadManager bekerja per TaskId, jadi tugas dicari dari antrean lewat id episode.
     */
    fun episodeDownload(id: EpisodeId, action: EpisodeDownloadAction) = runAction {
        when (action) {
            EpisodeDownloadAction.START -> Unit
            EpisodeDownloadAction.DELETE -> services.downloads.deleteEpisodeDownload(id)
            EpisodeDownloadAction.PAUSE,
            EpisodeDownloadAction.RESUME,
            EpisodeDownloadAction.RETRY,
            EpisodeDownloadAction.CANCEL,
            -> {
                val task = services.downloads.observeQueue().first().firstOrNull { it.episodeId == id }
                    ?: return@runAction
                when (action) {
                    EpisodeDownloadAction.PAUSE -> services.downloads.pause(task.id)
                    EpisodeDownloadAction.RESUME -> services.downloads.resume(task.id)
                    EpisodeDownloadAction.RETRY -> services.downloads.retry(task.id)
                    else -> services.downloads.cancel(task.id)
                }
            }
        }
    }

    private fun episodeOf(id: EpisodeId): Episode? = uiState.value.episodes.firstOrNull { it.id == id }

    /** Menjalankan aksi ke layanan; galatnya ditampilkan lewat [AnimeUiState.error]. */
    private fun runAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            error.value = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = e.message ?: ACTION_ERROR
            }
        }
    }

    private suspend fun loadResume(): ResumeTarget? = try {
        services.library.resumeTarget(seriesId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val LOAD_ERROR = "Gagal memuat halaman anime"
        const val REFRESH_ERROR = "Gagal memperbarui anime"
        const val ACTION_ERROR = "Aksi gagal dijalankan"
    }
}

class AnimeViewModelFactory(
    private val services: YomiServices,
    private val seriesId: SeriesId,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = AnimeViewModel(services, seriesId) as T
}

/**
 * Penyambung halaman anime ke layanan. Perpindahan keluar lewat [navigation]. Kunci ViewModel memuat
 * id anime supaya tiap anime punya ViewModel sendiri.
 */
@Composable
fun AnimeHost(
    seriesId: SeriesId,
    navigation: AnimeNavigation,
    modifier: Modifier = Modifier,
) {
    val services = LocalYomiServices.current
    val viewModel: AnimeViewModel = viewModel(
        key = "anime:${seriesId.value}",
        factory = AnimeViewModelFactory(services, seriesId),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var defaultsNotice by remember { mutableStateOf(false) }

    AnimeScreen(
        state = state,
        actions = object : AnimeActions {
            override fun onBack() = navigation.back()
            override fun onRefresh() = viewModel.refresh()
            override fun onToggleFavorite() = viewModel.toggleFavorite()
            override fun onOpenSource() {
                val sourceId = state.series?.sourceId ?: return
                navigation.openSource(sourceId)
            }

            override fun onGenre(genre: String, inLibrary: Boolean) = navigation.searchGenre(genre, inLibrary)
            override fun onAlternatives() = navigation.alternatives()
            override fun onSaveCover() = navigation.saveCover()
            override fun onOpenDownloadDialog() = navigation.downloadDialog()
            override fun onOpenFilter() = navigation.filter()
            override fun onOpenSettings() = navigation.settings()

            // Tombol Mulai / Lanjut / Tonton ulang.
            override fun onResume() {
                val episodeId = state.resume?.episodeId ?: return
                navigation.play(episodeId)
            }

            override fun onOptions(options: EpisodeListOptions) = viewModel.setOptions(options)

            // TODO(core): simpan pilihan ini sebagai default semua anime; butuh field baru di AppSettings.
            override fun onSaveOptionsAsDefault() {
                defaultsNotice = true
            }

            // ---- Daftar episode (H1-B2) ----
            override fun onEpisode(id: EpisodeId) = navigation.play(id)
            override fun onSwipeBookmark(id: EpisodeId) = viewModel.toggleBookmark(id)
            override fun onSwipeWatched(id: EpisodeId) = viewModel.toggleWatched(id)
            override fun onToggleSelect(id: EpisodeId) = viewModel.toggleSelect(id)
            override fun onSelectAll() = viewModel.selectAll()
            override fun onInvertSelection() = viewModel.invertSelection()
            override fun onClearSelection() = viewModel.clearSelection()
            override fun onMarkWatched(watched: Boolean) = viewModel.markSelectedWatched(watched)
            override fun onBookmark(bookmarked: Boolean) = viewModel.bookmarkSelected(bookmarked)
            override fun onMarkPrevious() = viewModel.markAround(before = true)
            override fun onMarkFollowing() = viewModel.markAround(before = false)

            // TODO(H1-B4): dialog Unduh dengan cakupan "yang dipilih" dan "episode ini".
            override fun onDownloadSelected() = navigation.downloadDialog()

            override fun onEpisodeDownload(id: EpisodeId, action: EpisodeDownloadAction) {
                if (action == EpisodeDownloadAction.START) {
                    navigation.downloadDialog()
                } else {
                    viewModel.episodeDownload(id, action)
                }
            }
        },
        modifier = modifier,
    )

    if (defaultsNotice) {
        AlertDialog(
            onDismissRequest = { defaultsNotice = false },
            title = { Text(stringResource(R.string.notice_title)) },
            text = { Text(stringResource(R.string.anime_default_options_notice)) },
            confirmButton = {
                TextButton(onClick = { defaultsNotice = false }) { Text(stringResource(R.string.dialog_ok)) }
            },
        )
    }
}
