// app/src/main/java/id/yomi/app/ui/HistoryScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.yomi.app.library.HistoryItem
import id.yomi.app.library.HistoryText
import id.yomi.app.library.SeriesIds
import java.util.TimeZone

/** Tab Riwayat: anime yang pernah ditonton, dikelompokkan per hari. Ketuk untuk membuka halaman anime. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpen: (sourceKey: String, ref: String) -> Unit, vm: HistoryViewModel = viewModel()) {
    val zone = TimeZone.getDefault()
    val now = System.currentTimeMillis()

    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Hapus seluruh riwayat?") },
            text = { Text("Waktu dan posisi tonton dihapus. Tanda \"ditonton\" pada episode tetap ada.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearAll()
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Batal") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riwayat") },
                actions = {
                    TextButton(onClick = { confirmClear = true }, enabled = vm.groups.isNotEmpty()) { Text("Hapus semua") }
                },
            )
        },
    ) { padding ->
        when {
            vm.error != null -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Gagal memuat riwayat: ${vm.error}", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }

            vm.loaded && vm.groups.isEmpty() -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Belum ada riwayat. Tonton satu episode dulu.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
            }

            else -> LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                vm.groups.forEach { group ->
                    item(key = "day-${group.dayStartMillis}") {
                        Text(
                            HistoryText.dayLabel(group.dayStartMillis, now, zone),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(group.items, key = { "h-${it.seriesId}" }) { item ->
                        HistoryRowView(item, zone, onOpen, onRemove = { vm.remove(item.seriesId) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRowView(item: HistoryItem, zone: TimeZone, onOpen: (String, String) -> Unit, onRemove: () -> Unit) {
    val parsed = SeriesIds.parse(item.seriesId)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = parsed != null) { parsed?.let { onOpen(it.first, it.second) } }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = item.coverUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(HistoryText.line(item), style = MaterialTheme.typography.bodySmall)
        }
        Text(HistoryText.time(item.watchedAtMillis, zone), style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = onRemove) { Text("✕") }
    }
}
