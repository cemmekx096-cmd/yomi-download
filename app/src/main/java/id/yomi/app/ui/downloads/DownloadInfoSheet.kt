// path: app/src/main/java/id/yomi/app/ui/downloads/DownloadInfoSheet.kt
package id.yomi.app.ui.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.ConnectionInfo
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.DownloadKind
import id.yomi.app.contract.DownloadStatus
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.PartStateKind
import id.yomi.app.contract.SegmentProgress
import id.yomi.app.contract.SegmentSummary
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskDetail
import id.yomi.app.contract.TaskId
import id.yomi.app.contract.TaskState
import id.yomi.app.ui.component.DownloadProgressBar
import id.yomi.app.ui.theme.LocalYomiExtras
import id.yomi.app.ui.theme.YomiTheme

/** Lembar bawah Info unduhan. Ditutup lewat [DownloadsActions.onInfo] dengan null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadInfoSheet(
    detail: TaskDetail,
    actions: DownloadsActions,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = { actions.onInfo(null) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        DownloadInfoContent(detail = detail, actions = actions)
    }
}

/**
 * Isi lembar Info: judul persen dan status, tabel rincian, bar progres, garis status tiap bagian,
 * tombol Jeda (atau Lanjut, Coba lagi) dan Batal, lalu daftar koneksi atau segmen.
 * Keadaan "tunjukkan semua" dan konfirmasi Batal bersifat sementara dan dipegang di sini.
 */
@Composable
fun DownloadInfoContent(
    detail: TaskDetail,
    actions: DownloadsActions,
    modifier: Modifier = Modifier,
) {
    val task = detail.task
    var showParts by remember(task.id) { mutableStateOf(true) }
    var confirmCancel by remember { mutableStateOf(false) }
    val status = statusText(task)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.info_title, task.percent, status),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { actions.onInfo(null) }) {
                Icon(imageVector = Icons.Filled.Close, contentDescription = stringResource(R.string.info_close))
            }
        }
        InfoTable(detail = detail, status = status)
        DownloadProgressBar(fraction = task.percent / 100f, style = progressStyleOf(task.status))
        PartStrip(cells = stripCells(detail))
        ActionButtons(
            task = task,
            partsVisible = showParts,
            onToggleParts = { showParts = !showParts },
            actions = actions,
            onCancel = { confirmCancel = true },
        )
        if (showParts) PartsSection(detail = detail)
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text(stringResource(R.string.downloads_cancel_title)) },
            text = { Text(stringResource(R.string.downloads_cancel_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    actions.onCancel(task.id)
                    actions.onInfo(null)
                }) { Text(stringResource(R.string.downloads_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancel = false }) { Text(stringResource(R.string.downloads_confirm_no)) }
            },
        )
    }
}

@Composable
private fun InfoTable(detail: TaskDetail, status: String) {
    val task = detail.task
    val segments = detail.segments
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        InfoRow(R.string.info_name, detail.fileName)
        InfoRow(R.string.info_status, status)
        InfoRow(R.string.info_size, task.bytesTotal?.let { formatFileSize(it) } ?: "-")
        InfoRow(R.string.info_downloaded, downloadedSummary(task))
        InfoRow(R.string.info_speed, if (task.speedBytesPerSec > 0) formatSpeed(task.speedBytesPerSec) else "-")
        val eta = task.etaSeconds
        InfoRow(R.string.info_eta, if (eta != null && task.status == DownloadStatus.RUNNING) formatEta(eta) else "-")
        if (segments != null) {
            InfoRow(R.string.info_segments, stringResource(R.string.info_segments_value, segments.running, segments.done, segments.total))
        } else {
            InfoRow(
                R.string.info_support,
                stringResource(
                    if (detail.supportsResume) R.string.info_support_yes else R.string.info_support_no,
                    detail.connections.size,
                ),
                valueColor = if (detail.supportsResume) LocalYomiExtras.current.success else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun InfoRow(
    @StringRes label: Int,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Garis tipis di bawah bar progres: satu petak per koneksi (file utuh) atau per segmen yang sedang
 * diunduh (HLS), jadi hanya 4 sampai 12 petak sesuai pengaturan. Tiap petak terisi sesuai persennya.
 */
@Composable
private fun PartStrip(cells: List<StripCell>) {
    if (cells.isEmpty()) return
    val extras = LocalYomiExtras.current
    val colors = MaterialTheme.colorScheme
    val fill = extras.success
    val failed = colors.error
    val track = colors.surfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
    ) {
        val gap = 3.dp.toPx()
        val count = cells.size
        val cellWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        cells.forEachIndexed { index, cell ->
            val x = index * (cellWidth + gap)
            drawRect(color = track, topLeft = Offset(x, 0f), size = Size(cellWidth, size.height))
            val filled = cellWidth * cell.percent.coerceIn(0, 100) / 100f
            if (filled > 0f) {
                drawRect(
                    color = if (cell.state == PartStateKind.FAILED) failed else fill,
                    topLeft = Offset(x, 0f),
                    size = Size(filled, size.height),
                )
            }
        }
    }
}

@Composable
private fun ActionButtons(
    task: TaskState,
    partsVisible: Boolean,
    onToggleParts: () -> Unit,
    actions: DownloadsActions,
    onCancel: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedIconButton(onClick = onToggleParts) {
            Icon(
                imageVector = if (partsVisible) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(if (partsVisible) R.string.info_parts_hide else R.string.info_parts_show),
            )
        }
        when (infoPrimaryAction(task.status)) {
            InfoAction.PAUSE -> FilledTonalButton(onClick = { actions.onPause(task.id) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Pause, contentDescription = null)
                Text(stringResource(R.string.downloads_menu_pause), modifier = Modifier.padding(start = 8.dp))
            }
            InfoAction.RESUME -> FilledTonalButton(onClick = { actions.onResume(task.id) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.downloads_menu_resume), modifier = Modifier.padding(start = 8.dp))
            }
            InfoAction.RETRY -> FilledTonalButton(onClick = { actions.onRetry(task.id) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text(stringResource(R.string.downloads_retry), modifier = Modifier.padding(start = 8.dp))
            }
            null -> Spacer(modifier = Modifier.weight(1f))
        }
        OutlinedButton(onClick = onCancel) {
            Text(stringResource(R.string.downloads_menu_cancel))
        }
    }
}

/** Daftar rincian: koneksi (file utuh) atau segmen yang sedang diunduh (HLS). Bisa disembunyikan. */
@Composable
private fun PartsSection(detail: TaskDetail) {
    val isHls = detail.segments != null
    val rows = partRows(detail)
    Text(
        text = stringResource(
            if (isHls) R.string.info_parts_active_segments else R.string.info_parts_connections,
            rows.size,
        ),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    if (rows.isEmpty()) {
        Text(
            text = stringResource(R.string.info_no_active_parts),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        rows.forEach { PartRowItem(it) }
    }
}

@Composable
private fun PartRowItem(row: PartRow) {
    val bytesDone = row.bytesDone
    val bytesTotal = row.bytesTotal
    val trailing = if (bytesDone != null && bytesTotal != null) {
        "${row.percent}% · ${formatFileSize(bytesDone)} / ${formatFileSize(bytesTotal)}"
    } else {
        "${row.percent}%"
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = row.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(44.dp),
        )
        Text(
            text = partStateText(row.state),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun partStateText(state: PartStateKind): String = when (state) {
    PartStateKind.RUNNING -> stringResource(R.string.info_part_running)
    PartStateKind.DONE -> stringResource(R.string.info_part_done)
    PartStateKind.PENDING -> stringResource(R.string.info_part_pending)
    PartStateKind.FAILED -> stringResource(R.string.info_part_failed)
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

private fun previewTask(percent: Int) = TaskState(
    id = TaskId("task-1"),
    episodeId = EpisodeId("demo:x#1"),
    seriesId = SeriesId("demo:x"),
    seriesTitle = "The Remarried Empress",
    episodeLabel = "Episode 1",
    status = DownloadStatus.RUNNING,
    percent = percent,
    bytesDone = 71_680_000L * percent / 100,
    bytesTotal = 71_680_000L,
    speedBytesPerSec = 1_070_000L,
    etaSeconds = 61L,
    queuePosition = 1,
)

@Preview(showBackground = true, name = "Info: file utuh")
@Composable
private fun InfoHttpPreview() {
    YomiTheme(display = DisplaySettings()) {
        DownloadInfoContent(
            detail = TaskDetail(
                task = previewTask(8),
                fileName = "The Remarried Empress - Episode 1.mp4",
                kind = DownloadKind.HTTP_RANGE,
                supportsResume = true,
                connections = List(4) { index ->
                    ConnectionInfo(index, PartStateKind.RUNNING, 300_000L * (index + 1), 4_474_000L)
                },
                segments = null,
            ),
            actions = previewActions,
        )
    }
}

@Preview(showBackground = true, name = "Info: HLS")
@Composable
private fun InfoHlsPreview() {
    YomiTheme(display = DisplaySettings()) {
        DownloadInfoContent(
            detail = TaskDetail(
                task = previewTask(35),
                fileName = "The Remarried Empress - Episode 2.mp4",
                kind = DownloadKind.HLS,
                supportsResume = true,
                connections = emptyList(),
                segments = SegmentSummary(
                    total = 120,
                    done = 42,
                    running = 4,
                    failed = 0,
                    map = List(120) { index ->
                        when {
                            index < 42 -> PartStateKind.DONE
                            index < 46 -> PartStateKind.RUNNING
                            else -> PartStateKind.PENDING
                        }
                    },
                    active = List(4) { SegmentProgress(index = 42 + it, percent = 20 + it * 20) },
                ),
            ),
            actions = previewActions,
        )
    }
}
