// path: app/src/main/java/id/yomi/app/ui/downloads/DownloadsScreen.kt
package id.yomi.app.ui.downloads

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.ui.component.EmptyState
import id.yomi.app.ui.component.LoadingPosterGrid
import id.yomi.app.ui.theme.YomiTheme

/**
 * Layar Unduhan: judul, dua tab (Antrean dan Selesai) berlencana jumlah, dan isi tab.
 * Stateless. Padding dari cangkang dipasang pemanggil lewat [modifier].
 */
@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    actions: DownloadsActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.tab_downloads),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        )
        TabRow(selectedTabIndex = state.tab.ordinal) {
            Tab(
                selected = state.tab == DownloadsTab.QUEUE,
                onClick = { actions.onTab(DownloadsTab.QUEUE) },
                text = { Text(stringResource(R.string.downloads_tab_with_count, stringResource(R.string.downloads_tab_queue), state.queueCount)) },
            )
            Tab(
                selected = state.tab == DownloadsTab.COMPLETED,
                onClick = { actions.onTab(DownloadsTab.COMPLETED) },
                text = { Text(stringResource(R.string.downloads_tab_with_count, stringResource(R.string.downloads_tab_completed), state.completedCount)) },
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            val error = state.error
            when {
                state.isLoading -> LoadingPosterGrid(modifier = Modifier.fillMaxSize())
                error != null -> EmptyState(message = error)
                state.tab == DownloadsTab.QUEUE -> QueueTab(
                    queue = state.queue,
                    fabMode = state.fabMode,
                    actions = actions,
                )
                else -> CompletedTab(
                    groups = state.completed,
                    selected = state.selected,
                    actions = actions,
                    relativeDates = state.relativeDates,
                    datePattern = state.datePattern,
                )
            }
        }
        val info = state.info
        if (info != null) {
            DownloadInfoSheet(detail = info, actions = actions)
        }
    }
}

private val previewActions = object : DownloadsActions {
    override fun onTab(tab: DownloadsTab) = Unit
    override fun onPause(id: TaskId) = Unit
    override fun onResume(id: TaskId) = Unit
    override fun onRetry(id: TaskId) = Unit
    override fun onCancel(id: TaskId) = Unit
    override fun onCancelSeries(id: SeriesId) = Unit
    override fun onMoveUp(id: TaskId) = Unit
    override fun onMoveDown(id: TaskId) = Unit
    override fun onPauseAll() = Unit
    override fun onResumeAll() = Unit
    override fun onCancelAll() = Unit
    override fun onInfo(id: TaskId?) = Unit
    override fun onOpenSeries(id: SeriesId) = Unit
    override fun onPlay(id: EpisodeId) = Unit
    override fun onToggleSelect(id: TaskId) = Unit
    override fun onClearSelection() = Unit
    override fun onRemoveFromList(ids: Set<TaskId>) = Unit
    override fun onDeleteFiles(ids: Set<TaskId>) = Unit
    override fun onClearCompleted() = Unit
}

private fun task(index: Int, status: DownloadStatus, percent: Int, error: String? = null) = TaskState(
    id = TaskId("task-$index"),
    episodeId = EpisodeId("demo:x#$index"),
    seriesId = SeriesId("demo:x"),
    seriesTitle = "The Remarried Empress",
    episodeLabel = "Episode $index",
    status = status,
    percent = percent,
    bytesDone = 150_000_000L * percent / 100,
    bytesTotal = 150_000_000L,
    speedBytesPerSec = if (status == DownloadStatus.RUNNING) 2_400_000L else 0L,
    etaSeconds = if (status == DownloadStatus.RUNNING) 45L else null,
    queuePosition = index,
    error = error,
)

@Preview(showBackground = true, name = "Antrean")
@Composable
private fun DownloadsScreenPreview() {
    YomiTheme(display = DisplaySettings()) {
        DownloadsScreen(
            state = DownloadsUiState(
                queue = listOf(
                    task(1, DownloadStatus.RUNNING, 35),
                    task(2, DownloadStatus.QUEUED, 0),
                    task(3, DownloadStatus.PAUSED, 60),
                    task(4, DownloadStatus.MERGING, 100),
                    task(5, DownloadStatus.FAILED, 12, error = "Server menolak (HTTP 403)"),
                ),
            ),
            actions = previewActions,
        )
    }
}

@Preview(showBackground = true, name = "Antrean kosong")
@Composable
private fun DownloadsScreenEmptyPreview() {
    YomiTheme(display = DisplaySettings()) {
        DownloadsScreen(state = DownloadsUiState(), actions = previewActions)
    }
}
