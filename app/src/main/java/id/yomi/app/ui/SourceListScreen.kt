// app/src/main/java/id/yomi/app/ui/SourceListScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.Sources
import id.yomi.app.sources.SourceStatusText
import id.yomi.app.sources.StatusLevel

/** Layar Sumber: semua sumber dengan status, saklar aktif, tombol uji; ketuk untuk pengaturannya. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceListScreen(onOpen: (String) -> Unit, onOpenSettings: () -> Unit, vm: SourceListViewModel = viewModel()) {
    val disabled by Sources.disabled.collectAsState()
    // Dibaca agar layar menggambar ulang setelah uji sumber selesai.
    @Suppress("UNUSED_VARIABLE") val tick = vm.healthTick
    val now = System.currentTimeMillis()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sumber") },
                actions = { TextButton(onClick = onOpenSettings) { Text("Pengaturan") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            items(vm.keys, key = { it }) { key ->
                val status = SourceStatusText.view(vm.health(key), now)
                val enabled = key !in disabled
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(key) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(vm.displayName(key), style = MaterialTheme.typography.titleMedium)
                            Text(
                                status.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = levelColor(status.level),
                            )
                        }
                        Switch(checked = enabled, onCheckedChange = { vm.setEnabled(key, it) })
                    }
                    status.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.test(key) }, enabled = key !in vm.testing) {
                            Text(if (key in vm.testing) "Menguji…" else "Uji sumber")
                        }
                        Text("Pengaturan ›", style = MaterialTheme.typography.labelLarge)
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun levelColor(level: StatusLevel): Color = when (level) {
    StatusLevel.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusLevel.GOOD -> MaterialTheme.colorScheme.primary
    StatusLevel.WARN -> MaterialTheme.colorScheme.tertiary
    StatusLevel.BAD -> MaterialTheme.colorScheme.error
}
