// path: app/src/main/java/id/yomi/app/ui/downloads/QueueTab.kt
package id.yomi.app.ui.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.ui.component.DownloadProgressBar
import id.yomi.app.ui.component.EmptyState
import id.yomi.app.ui.theme.YomiTheme

/**
 * Tab Antrean: satu daftar urut antrean, menu titik tiga per baris, dan tombol melayang
 * "Jeda semua" atau "Lanjutkan semua". Konfirmasi Batal ditangani di sini (keadaan sementara layar).
 */
@Composable
fun QueueTab(
    queue: List<TaskState>,
    fabMode: QueueFabMode?,
    actions: DownloadsActions,
    modifier: Modifier = Modifier,
) {
    var confirmCancel by remember { mutableStateOf<TaskState?>(null) }
    var confirmCancelSeries by remember { mutableStateOf<TaskState?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        if (queue.isEmpty()) {
            EmptyState(message = stringResource(R.string.downloads_empty_queue))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Ruang bawah supaya baris terakhir tidak tertutup tombol melayang.
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(queue, key = { it.id.value }) { task ->
                    QueueRow(
                        task = task,
                        queueSize = queue.size,
                        actions = actions,
                        onAskCancel = { confirmCancel = task },
                        onAskCancelSeries = { confirmCancelSeries = task },
                    )
                    HorizontalDivider()
                }
            }
        }

        if (fabMode != null) {
            val pauseAll = fabMode == QueueFabMode.PAUSE_ALL
            ExtendedFloatingActionButton(
                onClick = { if (pauseAll) actions.onPauseAll() else actions.onResumeAll() },
                icon = {
                    Icon(
                        imageVector = if (pauseAll) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        stringResource(if (pauseAll) R.string.downloads_fab_pause_all else R.string.downloads_fab_resume_all),
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            )
        }
    }

    confirmCancel?.let { task ->
        AlertDialog(
            onDismissRequest = { confirmCancel = null },
            title = { Text(stringResource(R.string.downloads_cancel_title)) },
            text = { Text(stringResource(R.string.downloads_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = null
                    actions.onCancel(task.id)
                }) { Text(stringResource(R.string.downloads_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = null }) { Text(stringResource(R.string.downloads_confirm_no)) }
            },
        )
    }

    confirmCancelSeries?.let { task ->
        AlertDialog(
            onDismissRequest = { confirmCancelSeries = null },
            title = { Text(stringResource(R.string.downloads_cancel_series_title)) },
            text = { Text(stringResource(R.string.downloads_cancel_series_body, task.seriesTitle)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancelSeries = null
                    actions.onCancelSeries(task.seriesId)
                }) { Text(stringResource(R.string.downloads_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancelSeries = null }) { Text(stringResource(R.string.downloads_confirm_no)) }
            },
        )
    }
}

@Composable
private fun QueueRow(
    task: TaskState,
    queueSize: Int,
    actions: DownloadsActions,
    onAskCancel: () -> Unit,
    onAskCancelSeries: () -> Unit,
) {
    val capabilities = rowCapabilities(task, queueSize)
    val style = progressStyleOf(task.status)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { actions.onInfo(task.id) }
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.seriesTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${task.episodeLabel} · ${statusText(task)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RowMenu(
                task = task,
                capabilities = capabilities,
                actions = actions,
                onAskCancel = onAskCancel,
                onAskCancelSeries = onAskCancelSeries,
            )
        }
        Column(
            modifier = Modifier.padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DownloadProgressBar(fraction = task.percent / 100f, style = style)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.downloads_percent, task.percent),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = detailText(task),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val skipLabel = task.skipLabel
            if (task.status == DownloadStatus.PAUSED && skipLabel != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = task.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { actions.onContinueWithout(task.id) }) {
                        Text(skipLabel)
                    }
                }
            }
            queueNoteOf(task)?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (task.status == DownloadStatus.FAILED) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = task.error ?: stringResource(R.string.downloads_status_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { actions.onRetry(task.id) }) {
                        Text(stringResource(R.string.downloads_retry))
                    }
                }
            }
        }
    }
}

@Composable
internal fun statusText(task: TaskState): String = when (task.status) {
    DownloadStatus.RUNNING -> stringResource(R.string.downloads_status_running)
    DownloadStatus.QUEUED -> stringResource(R.string.downloads_status_queued, task.queuePosition)
    DownloadStatus.PAUSED -> stringResource(R.string.downloads_status_paused)
    DownloadStatus.MERGING -> stringResource(R.string.downloads_status_merging)
    DownloadStatus.COMPLETED -> stringResource(R.string.downloads_status_completed)
    DownloadStatus.FAILED -> stringResource(R.string.downloads_status_failed)
}

/** Teks kanan di bawah bar: "kecepatan · sisa waktu" saat berjalan, selain itu "terunduh dari total". */
@Composable
private fun detailText(task: TaskState): String {
    val total = task.bytesTotal
    return if (task.status == DownloadStatus.RUNNING && task.speedBytesPerSec > 0) {
        stringResource(R.string.downloads_speed_eta, formatSpeed(task.speedBytesPerSec), formatEta(task.etaSeconds))
    } else if (total != null) {
        stringResource(R.string.downloads_progress_detail, formatFileSize(task.bytesDone), formatFileSize(total))
    } else {
        formatFileSize(task.bytesDone)
    }
}

@Composable
private fun RowMenu(
    task: TaskState,
    capabilities: RowCapabilities,
    actions: DownloadsActions,
    onAskCancel: () -> Unit,
    onAskCancelSeries: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val close = { open = false }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.downloads_more),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = close) {
            if (capabilities.canMoveUp) MenuEntry(R.string.downloads_menu_move_up, close) { actions.onMoveUp(task.id) }
            if (capabilities.canMoveDown) MenuEntry(R.string.downloads_menu_move_down, close) { actions.onMoveDown(task.id) }
            if (capabilities.canPause) MenuEntry(R.string.downloads_menu_pause, close) { actions.onPause(task.id) }
            if (capabilities.canResume) MenuEntry(R.string.downloads_menu_resume, close) { actions.onResume(task.id) }
            MenuEntry(R.string.downloads_menu_cancel, close, onAskCancel)
            MenuEntry(R.string.downloads_menu_info, close) { actions.onInfo(task.id) }
            MenuEntry(R.string.downloads_menu_cancel_series, close, onAskCancelSeries)
        }
    }
}

@Composable
private fun MenuEntry(@StringRes label: Int, close: () -> Unit, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            close()
            onClick()
        },
    )
}
