// path: app/src/main/java/id/yomi/app/ui/downloads/CompletedTab.kt
package id.yomi.app.ui.downloads

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.CompletedDownload
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.TaskId
import id.yomi.app.ui.component.EmptyState
import id.yomi.app.ui.component.dateLabel
import id.yomi.app.ui.component.formatDay
import id.yomi.app.ui.theme.YomiTheme
import java.util.TimeZone

/**
 * Tab Selesai: riwayat unduhan per tanggal selesai. Ketuk membuka halaman anime, tekan lama masuk
 * mode pilih, menu titik tiga per baris (Putar, Buka anime, Info, Hapus dari daftar, Hapus file),
 * dan menu titik tiga di atas (Hapus semua dari daftar). Konfirmasi hapus ditangani di sini.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompletedTab(
    groups: List<DatedGroup<CompletedDownload>>,
    selected: Set<TaskId>,
    actions: DownloadsActions,
    modifier: Modifier = Modifier,
    relativeDates: Boolean = true,
    datePattern: String? = null,
) {
    val selecting = selected.isNotEmpty()
    val allIds = remember(groups) { completedIds(groups) }
    var confirmClear by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Set<TaskId>?>(null) }
    val todayText = stringResource(R.string.date_today)
    val yesterdayText = stringResource(R.string.date_yesterday)
    val now = remember(groups) { System.currentTimeMillis() }
    val zoneOffset = remember(now) { TimeZone.getDefault().getOffset(now).toLong() }

    Column(modifier = modifier.fillMaxSize()) {
        if (selecting) {
            SelectionBar(
                count = selected.size,
                onClear = actions::onClearSelection,
                onSelectAll = { allIds.filterNot { it in selected }.forEach(actions::onToggleSelect) },
                onRemove = { actions.onRemoveFromList(selected) },
                onDelete = { pendingDelete = selected },
            )
        } else {
            SummaryBar(
                count = groups.sumOf { it.items.size },
                totalBytes = totalCompletedSize(groups),
                onClearAll = { confirmClear = true },
            )
        }

        if (groups.isEmpty()) {
            EmptyState(message = stringResource(R.string.completed_empty))
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                groups.forEach { group ->
                    item(key = "header:${group.dayStartMillis}") {
                        Text(
                            text = dateLabel(
                                dayStartMillis = group.dayStartMillis,
                                nowMillis = now,
                                zoneOffsetMillis = zoneOffset,
                                relative = relativeDates,
                                todayText = todayText,
                                yesterdayText = yesterdayText,
                                format = { formatDay(it, datePattern) },
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(group.items, key = { "${group.dayStartMillis}:${it.taskId.value}" }) { download ->
                        CompletedRow(
                            download = download,
                            selecting = selecting,
                            isSelected = download.taskId in selected,
                            actions = actions,
                            onAskDelete = { pendingDelete = setOf(download.taskId) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.completed_confirm_clear_title)) },
            text = { Text(stringResource(R.string.completed_confirm_clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    actions.onClearCompleted()
                }) { Text(stringResource(R.string.completed_confirm_clear_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.completed_confirm_cancel)) }
            },
        )
    }

    pendingDelete?.let { ids ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.completed_confirm_delete_title)) },
            text = { Text(stringResource(R.string.completed_confirm_delete_body, ids.size)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    actions.onDeleteFiles(ids)
                }) { Text(stringResource(R.string.completed_confirm_delete_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.completed_confirm_cancel)) }
            },
        )
    }
}

@Composable
private fun SummaryBar(count: Int, totalBytes: Long, onClearAll: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.completed_summary, count, formatFileSize(totalBytes)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.downloads_more))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.completed_menu_clear_all)) },
                    enabled = count > 0,
                    onClick = {
                        open = false
                        onClearAll()
                    },
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onRemove: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClear) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.completed_clear_selection))
        }
        Text(
            text = stringResource(R.string.completed_selected_count, count),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.completed_select_all))
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.RemoveCircleOutline, contentDescription = stringResource(R.string.completed_remove_from_list))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.completed_delete_files))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompletedRow(
    download: CompletedDownload,
    selecting: Boolean,
    isSelected: Boolean,
    actions: DownloadsActions,
    onAskDelete: () -> Unit,
) {
    val highlight = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlight)
            .combinedClickable(
                onClick = {
                    if (selecting) actions.onToggleSelect(download.taskId) else actions.onOpenSeries(download.seriesId)
                },
                onLongClick = { if (!selecting) actions.onToggleSelect(download.taskId) },
            )
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Checkbox(checked = isSelected, onCheckedChange = null)
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = download.seriesTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${download.episodeLabel} · ${completedMeta(download)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!download.fileExists) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.completed_file_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { actions.onRemoveFromList(setOf(download.taskId)) }) {
                        Text(stringResource(R.string.completed_remove_from_list))
                    }
                }
            }
        }
        if (!selecting) {
            CompletedMenu(download = download, actions = actions, onAskDelete = onAskDelete)
        }
    }
}

@Composable
private fun CompletedMenu(download: CompletedDownload, actions: DownloadsActions, onAskDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val close = { open = false }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.downloads_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = close) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.completed_menu_play)) },
                enabled = download.fileExists,
                onClick = {
                    close()
                    actions.onPlay(download.episodeId)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.completed_menu_open)) },
                onClick = {
                    close()
                    actions.onOpenSeries(download.seriesId)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.downloads_menu_info)) },
                onClick = {
                    close()
                    actions.onInfo(download.taskId)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.completed_remove_from_list)) },
                onClick = {
                    close()
                    actions.onRemoveFromList(setOf(download.taskId))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.completed_delete_files)) },
                onClick = {
                    close()
                    onAskDelete()
                },
            )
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

private fun sample(index: Int, exists: Boolean = true) = CompletedDownload(
    taskId = TaskId("task-$index"),
    episodeId = EpisodeId("demo:x#$index"),
    seriesId = SeriesId("demo:x"),
    seriesTitle = "The Remarried Empress",
    episodeLabel = "Episode $index",
    sizeBytes = 25_300_000L,
    format = "mp4",
    sourceName = "Sumber Demo",
    completedAtMillis = 0L,
    fileExists = exists,
    fileUri = null,
)

@Preview(showBackground = true, name = "Selesai")
@Composable
private fun CompletedTabPreview() {
    val today = System.currentTimeMillis().let { it - it % 86_400_000L }
    YomiTheme(display = DisplaySettings()) {
        CompletedTab(
            groups = listOf(
                DatedGroup(today, listOf(sample(1), sample(2, exists = false))),
                DatedGroup(today - 3 * 86_400_000L, listOf(sample(3))),
            ),
            selected = setOf(TaskId("task-1")),
            actions = previewActions,
        )
    }
}
