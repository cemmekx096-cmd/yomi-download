// app/src/main/java/id/yomi/app/ui/StatsScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.stats.StatsText

/** Statistik pustaka, tontonan, dan unduhan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onBack: () -> Unit, vm: StatsViewModel = viewModel()) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistik") },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Kembali") } },
            )
        },
    ) { padding ->
        val stats = vm.stats
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopStart) {
            when {
                vm.error != null -> Text(vm.error.orEmpty(), modifier = Modifier.padding(24.dp))
                stats == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    if (StatsText.isEmpty(stats)) {
                        item {
                            Text(
                                "Belum ada data. Suka beberapa anime, tonton, atau unduh episode; angkanya akan muncul di sini.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    StatsText.sections(stats).forEach { section ->
                        item(key = "h-${section.title}") { SettingsHeader(section.title) }
                        items(section.rows, key = { "r-${section.title}-${it.label}" }) { row ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(row.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(row.value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
