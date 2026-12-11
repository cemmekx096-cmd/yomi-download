// app/src/main/java/id/yomi/app/ui/SourceSettingsScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Pengaturan sumber: kolom cookie dan User-Agent dari browser pengguna sendiri (untuk situs yang
 * dilindungi Cloudflare). Tahap ini baru menyimpan dan memeriksa isian; pengirimannya ke jaringan menyusul.
 */
@Composable
fun SourceSettingsScreen(vm: SourceSettingsViewModel = viewModel()) {
    val status = vm.status()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sumber: ${vm.spec.displayName}", style = MaterialTheme.typography.titleLarge)
        Text(
            "Bila situs meminta verifikasi Cloudflare, buka situsnya di browser, lalu salin cookie dan " +
                "User-Agent dari browser yang sama (lewat extension cookie). Format teks header, cookies.txt, " +
                "atau JSON semuanya bisa. Cookie ini rahasia, jangan dibagikan.",
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
            value = vm.rawCookies,
            onValueChange = vm::onCookies,
            label = { Text("Cookie") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = vm.userAgent,
            onValueChange = vm::onUserAgent,
            label = { Text("User-Agent browser") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            status.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(
                if (status.usable) "Siap dipakai." else "Belum siap dipakai.",
                style = MaterialTheme.typography.labelLarge,
                color = if (status.usable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::save, enabled = vm.dirty) { Text("Simpan") }
            OutlinedButton(onClick = vm::clear) { Text("Hapus") }
        }
        vm.notice?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
    }
}
