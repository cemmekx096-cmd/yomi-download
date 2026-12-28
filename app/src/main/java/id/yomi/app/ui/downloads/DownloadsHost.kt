// path: app/src/main/java/id/yomi/app/ui/downloads/DownloadsHost.kt
package id.yomi.app.ui.downloads

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.YomiServices
import id.yomi.app.ui.LocalYomiServices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel tipis untuk Unduhan: memetakan `downloads.*` ke [DownloadsUiState] dan meneruskan aksi.
 * TODO(core): galat dari aksi (jeda, batal, dan seterusnya) belum ditampilkan; engine nyata sebaiknya
 * mengembalikan hasil lewat aliran status, bukan melempar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModel(private val services: YomiServices) : ViewModel() {
    private val tab = MutableStateFlow(DownloadsTab.QUEUE)
    private val selected = MutableStateFlow<Set<TaskId>>(emptySet())
    private val infoId = MutableStateFlow<TaskId?>(null)

    private val detail: Flow<TaskDetail?> = infoId.flatMapLatest { id ->
        if (id == null) flowOf<TaskDetail?>(null) else services.downloads.observeDetail(id)
    }

    private val base: Flow<DownloadsUiState> = combine(
        tab,
        selected,
        detail,
        services.downloads.observeQueue(),
        services.downloads.observeCompleted(),
    ) { currentTab, currentSelected, info, queue, completed ->
        DownloadsUiState(
            tab = currentTab,
            queue = queue,
            completed = completed,
            selected = currentSelected,
            info = info,
        )
    }

    val uiState: StateFlow<DownloadsUiState> = combine(base, services.settings.settings) { state, settings ->
        state.copy(
            relativeDates = settings.display.relativeTimestamps,
            datePattern = settings.display.dateFormat,
        )
    }
        .catch { error -> emit(DownloadsUiState(error = error.message ?: LOAD_ERROR)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DownloadsUiState(isLoading = true))

    fun setTab(newTab: DownloadsTab) {
        tab.value = newTab
    }

    fun toggleSelect(id: TaskId) {
        selected.value = if (id in selected.value) selected.value - id else selected.value + id
    }

    fun clearSelection() {
        selected.value = emptySet()
    }

    fun showInfo(id: TaskId?) {
        infoId.value = id
    }

    fun pause(id: TaskId) = launchAction { services.downloads.pause(id) }
    fun resume(id: TaskId) = launchAction { services.downloads.resume(id) }
    fun retry(id: TaskId) = launchAction { services.downloads.retry(id) }
    fun continueWithout(id: TaskId) = launchAction { services.downloads.continueWithoutTrack(id) }
    fun cancel(id: TaskId) = launchAction { services.downloads.cancel(id) }
    fun cancelSeries(id: SeriesId) = launchAction { services.downloads.cancelAllForSeries(id) }
    fun moveUp(id: TaskId) = launchAction { services.downloads.moveUp(id) }
    fun moveDown(id: TaskId) = launchAction { services.downloads.moveDown(id) }
    fun pauseAll() = launchAction { services.downloads.pauseAll() }
    fun resumeAll() = launchAction { services.downloads.resumeAll() }
    fun cancelAll() = launchAction { services.downloads.cancelAll() }

    fun removeFromList(ids: Set<TaskId>) = launchAction {
        services.downloads.removeFromCompleted(ids)
        clearSelection()
    }

    fun deleteFiles(ids: Set<TaskId>) = launchAction {
        services.downloads.deleteFiles(ids)
        clearSelection()
    }

    fun clearCompleted() = launchAction {
        services.downloads.clearCompleted()
        clearSelection()
    }

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val LOAD_ERROR = "Gagal memuat unduhan"
    }
}

class DownloadsViewModelFactory(private val services: YomiServices) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = DownloadsViewModel(services) as T
}

/**
 * Penyambung Unduhan ke layanan. Navigasi ([openSeries], [playEpisode]) diberikan pemanggil.
 * Nama parameternya sengaja berbeda dari nama aksi (onOpenSeries, onPlay) agar tidak saling memanggil.
 * TODO(Batch 5): [playEpisode] dipakai menu Putar di tab Selesai.
 */
@Composable
fun DownloadsHost(
    openSeries: (SeriesId) -> Unit,
    playEpisode: (EpisodeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val services = LocalYomiServices.current
    val viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModelFactory(services))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Tombol kembali sistem membatalkan mode pilih di tab Selesai.
    BackHandler(enabled = state.selected.isNotEmpty()) { viewModel.clearSelection() }

    DownloadsScreen(
        state = state,
        actions = object : DownloadsActions {
            override fun onTab(tab: DownloadsTab) = viewModel.setTab(tab)
            override fun onPause(id: TaskId) = viewModel.pause(id)
            override fun onResume(id: TaskId) = viewModel.resume(id)
            override fun onRetry(id: TaskId) = viewModel.retry(id)
            override fun onContinueWithout(id: TaskId) = viewModel.continueWithout(id)
            override fun onCancel(id: TaskId) = viewModel.cancel(id)
            override fun onCancelSeries(id: SeriesId) = viewModel.cancelSeries(id)
            override fun onMoveUp(id: TaskId) = viewModel.moveUp(id)
            override fun onMoveDown(id: TaskId) = viewModel.moveDown(id)
            override fun onPauseAll() = viewModel.pauseAll()
            override fun onResumeAll() = viewModel.resumeAll()
            override fun onCancelAll() = viewModel.cancelAll()
            override fun onInfo(id: TaskId?) = viewModel.showInfo(id)
            override fun onOpenSeries(id: SeriesId) = openSeries(id)
            override fun onPlay(id: EpisodeId) = playEpisode(id)
            override fun onToggleSelect(id: TaskId) = viewModel.toggleSelect(id)
            override fun onClearSelection() = viewModel.clearSelection()
            override fun onRemoveFromList(ids: Set<TaskId>) = viewModel.removeFromList(ids)
            override fun onDeleteFiles(ids: Set<TaskId>) = viewModel.deleteFiles(ids)
            override fun onClearCompleted() = viewModel.clearCompleted()
        },
        modifier = modifier,
    )
}
