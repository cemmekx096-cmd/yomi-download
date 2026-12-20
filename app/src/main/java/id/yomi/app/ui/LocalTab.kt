// app/src/main/java/id/yomi/app/ui/LocalTab.kt
package id.yomi.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/** Tab "Dari perangkat": pilih folder anime, pindai ulang, dan lihat daftar anime lokal. */
@Composable
fun LocalTab(vm: LocalTabViewModel = viewModel()) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.pick(uri)
    }
    Column {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = vm.folderLabel?.let { "Folder: $it" } ?: "Belum ada folder dipilih",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(null) }) {
                    Text(if (vm.folderLabel == null) "Pilih folder" else "Ganti folder")
                }
                if (vm.folderLabel != null) {
                    OutlinedButton(onClick = vm::rescan, enabled = !vm.scanning) {
                        Text(if (vm.scanning) "Memindai…" else "Pindai ulang")
                    }
                }
            }
            vm.message?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
            }
        }
        SeriesGrid(
            series = vm.series,
            emptyText = "Belum ada anime. Pilih folder yang berisi subfolder per anime, tiap subfolder berisi file video episodenya.",
            onClick = null,
        )
    }
}
