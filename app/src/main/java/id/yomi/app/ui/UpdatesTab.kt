// app/src/main/java/id/yomi/app/ui/UpdatesTab.kt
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.yomi.app.library.HistoryText
import id.yomi.app.library.SeriesIds
import id.yomi.app.library.UpdateItem
import id.yomi.app.library.UpdatesText
import java.util.TimeZone

/** Isi tab Diperbarui di Home. Ketuk entri untuk membuka halaman anime. */
@Composable
fun UpdatesTab(onOpen: (sourceKey: String, ref: String) -> Unit, vm: UpdatesViewModel = viewModel()) {
    val zone = TimeZone.getDefault()
    val now = System.currentTimeMillis()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = vm::checkNow, enabled = !vm.checking) { Text("Periksa sekarang") }
            OutlinedButton(onClick = vm::markSeen, enabled = vm.groups.isNotEmpty()) { Text("Tandai dilihat") }
            if (vm.checking) CircularProgressIndicator(Modifier.width(24.dp).aspectRatio(1f), strokeWidth = 2.dp)
        }
        vm.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (vm.loaded && vm.groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Belum ada episode baru. Suka sebuah anime, lalu ketuk \"Periksa sekarang\" (atau tunggu pemeriksaan otomatis).",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                vm.groups.forEach { group ->
                    item(key = "day-${group.dayStartMillis}") {
                        Text(
                            HistoryText.dayLabel(group.dayStartMillis, now, zone),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(group.items, key = { "u-${group.dayStartMillis}-${it.seriesId}" }) { item ->
                        UpdateRowView(item, zone, onOpen)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateRowView(item: UpdateItem, zone: TimeZone, onOpen: (String, String) -> Unit) {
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
            Text(UpdatesText.line(item), style = MaterialTheme.typography.bodySmall)
        }
        Text(HistoryText.time(item.foundAtMillis, zone), style = MaterialTheme.typography.labelMedium)
    }
}
