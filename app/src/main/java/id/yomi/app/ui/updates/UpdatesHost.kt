// path: app/src/main/java/id/yomi/app/ui/updates/UpdatesHost.kt
package id.yomi.app.ui.updates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.YomiServices
import id.yomi.app.ui.LocalYomiServices
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ViewModel tipis untuk Diperbarui: memetakan `library.updates()` dan pengaturan tampilan ke [UpdatesUiState]. */
class UpdatesViewModel(private val services: YomiServices) : ViewModel() {
    private val refreshing = MutableStateFlow(false)
    private val refreshError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<UpdatesUiState> = combine(
        services.library.updates(),
        refreshing,
        refreshError,
        services.settings.settings,
    ) { groups, isRefreshing, error, settings ->
        UpdatesUiState(
            groups = groups,
            isRefreshing = isRefreshing,
            error = error,
            relativeDates = settings.display.relativeTimestamps,
            datePattern = settings.display.dateFormat,
        )
    }
        .catch { error -> emit(UpdatesUiState(error = error.message ?: LOAD_ERROR)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UpdatesUiState(isLoading = true))

    /** Memeriksa pembaruan. Diabaikan bila pemeriksaan sebelumnya masih berjalan. */
    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            refreshError.value = null
            try {
                services.library.checkUpdates()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                refreshError.value = e.message ?: REFRESH_ERROR
            } finally {
                refreshing.value = false
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val LOAD_ERROR = "Gagal memuat daftar pembaruan"
        const val REFRESH_ERROR = "Gagal memeriksa pembaruan"
    }
}

class UpdatesViewModelFactory(private val services: YomiServices) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = UpdatesViewModel(services) as T
}

/** Penyambung Diperbarui ke layanan. Navigasi ke halaman anime diberikan pemanggil. */
@Composable
fun UpdatesHost(
    onOpenSeries: (SeriesId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val services = LocalYomiServices.current
    val viewModel: UpdatesViewModel = viewModel(factory = UpdatesViewModelFactory(services))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    UpdatesScreen(
        state = state,
        actions = object : UpdatesActions {
            override fun onRefresh() {
                viewModel.refresh()
            }

            override fun onSeries(id: SeriesId) {
                onOpenSeries(id)
            }
        },
        modifier = modifier,
    )
}
