// app/src/main/java/id/yomi/app/ui/DownloadTestScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.download.manager.TestMode

/**
 * Layar uji unduhan (sementara, untuk mencoba mesin): tempel link, tekan Unduh, lihat persen, bar,
 * kecepatan, lalu coba Jeda, Lanjut, Batal, dan Coba lagi. Link dipakai apa adanya, tanpa penyedia.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadTestScreen(onPlay: (String) -> Unit, vm: DownloadTestViewModel = viewModel()) {
    val rows by vm.rows.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Unduh (uji)") }) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { InputCard(vm) }
            item { SettingsCard(vm) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Daftar unduhan (${rows.size})", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = vm::clearFinished) { Text("Bersihkan selesai") }
                }
            }
            if (rows.isEmpty()) {
                item { Text("Belum ada unduhan.", style = MaterialTheme.typography.bodyMedium) }
            }
            items(rows, key = { it.id }) { row ->
                DownloadTaskCard(
                    row = row,
                    onPause = { vm.pause(row.id) },
                    onResume = { vm.resume(row.id) },
                    onRetry = { vm.retry(row.id) },
                    onCancel = { vm.cancel(row.id) },
                    onSkipTrack = { vm.continueWithout(row.id) },
                    onPlay = { row.savedTo?.let(onPlay) },
                )
            }
            item {
                Text(
                    "Catatan: unduhan hanya berjalan selama app terbuka. Layanan latar belakang menyusul di tahap D6.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun InputCard(vm: DownloadTestViewModel) {
    var showHeaders by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = vm.urlText,
                onValueChange = { vm.urlText = it },
                label = { Text("Link (.mp4 atau .m3u8)") },
                supportingText = { Text("Atau beberapa baris bertanda, contoh 01_v:link, 01_a:link, 01_s:link: satu id menjadi satu tugas.") },
                minLines = 1,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModeButton("Otomatis", vm.mode == TestMode.AUTO) { vm.mode = TestMode.AUTO }
                ModeButton("HLS", vm.mode == TestMode.HLS) { vm.mode = TestMode.HLS }
                ModeButton("File", vm.mode == TestMode.FILE) { vm.mode = TestMode.FILE }
            }
            TextButton(onClick = { showHeaders = !showHeaders }) {
                Text(if (showHeaders) "Sembunyikan header" else "Header (opsional)")
            }
            if (showHeaders) {
                OutlinedTextField(
                    value = vm.headersText,
                    onValueChange = { vm.headersText = it },
                    label = { Text("Satu per baris, contoh Referer: https://situs.com/") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = vm::addDownload,
                enabled = vm.urlText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Unduh") }
            vm.message?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SettingsCard(vm: DownloadTestViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Sembunyikan pengaturan uji" else "Pengaturan uji")
            }
            if (expanded) {
                Stepper("Unduhan bersamaan: ${vm.maxTasks}", onMinus = { vm.changeMaxTasks(-1) }, onPlus = { vm.changeMaxTasks(1) })
                Stepper("Koneksi per file: ${vm.connections}", onMinus = { vm.changeConnections(-1) }, onPlus = { vm.changeConnections(1) })
                OutlinedTextField(
                    value = vm.limitText,
                    onValueChange = { vm.limitText = it },
                    label = { Text("Batas kecepatan (kosong = tanpa batas)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModeButton("kbps", !vm.limitMbps) { vm.limitMbps = false }
                    ModeButton("Mbps", vm.limitMbps) { vm.limitMbps = true }
                }
                Button(onClick = vm::applyLimit, modifier = Modifier.fillMaxWidth()) { Text("Terapkan batas") }
                Text(
                    text = vm.appliedLimitKbps?.let { "Batas aktif: $it kbps" } ?: "Batas aktif: tanpa batas",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun Stepper(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onMinus) { Text("−") }
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}

/** Tombol pilihan: terisi bila terpilih, hanya garis tepi bila tidak. */
@Composable
private fun RowScope.ModeButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = Modifier.weight(1f)) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f)) { Text(label) }
    }
}
