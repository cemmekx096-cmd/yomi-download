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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Pengaturan satu sumber: pengaturan miliknya (mis. kualitas bawaan) dan, untuk situs yang dilindungi
 * Cloudflare, kolom cookie dan User-Agent dari browser pengguna sendiri. Cookie baru disimpan dan
 * diperiksa; pengirimannya ke jaringan menyusul.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceSettingsScreen(onBack: () -> Unit, vm: SourceSettingsViewModel = viewModel()) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(vm.displayName) },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Kembali") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            vm.source?.let { SourcePreferencesSection(it) }
            if (vm.spec != null) CookieSection(vm)
            if (vm.source == null) Text("Sumber tidak dikenal.", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun CookieSection(vm: SourceSettingsViewModel) {
    val status = vm.status()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Cookie", style = MaterialTheme.typography.titleMedium)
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

        if (status != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                status.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(
                    if (status.usable) "Siap dipakai." else "Belum siap dipakai.",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (status.usable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::save, enabled = vm.dirty) { Text("Simpan") }
            OutlinedButton(onClick = vm::clear) { Text("Hapus") }
        }
        vm.notice?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
    }
}
