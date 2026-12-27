// app/src/main/java/id/yomi/app/ui/SettingsScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.yomi.app.contract.QualityPreference
import id.yomi.app.settings.SettingsChoices

/** Pengaturan app. Hanya berisi pengaturan yang sudah benar-benar berlaku. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenDownloadTest: () -> Unit,
    onOpenPlayerTest: () -> Unit,
    vm: SettingsViewModel = viewModel(),
) {
    val s by vm.settings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengaturan") },
                navigationIcon = { TextButton(onClick = onBack) { Text("‹ Kembali") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            TextButton(onClick = onOpenStats, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Lihat Statistik ›") }
            TextButton(onClick = onOpenSources, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Sumber (aktifkan, domain, cookie) ›") }
            HorizontalDivider()

            SettingsHeader("Anime lokal")
            LocalFolderControls()
            HorizontalDivider()

            SettingsHeader("Umum")
            SwitchRow(
                title = "Mode penyamaran",
                subtitle = "Tidak mencatat Riwayat, posisi tonton, dan tanda ditonton selama aktif.",
                checked = s.incognito,
                onChange = { on -> vm.update { it.copy(incognito = on) } },
            )
            HorizontalDivider()
            ChoiceRow(
                title = "Cek episode baru otomatis",
                options = SettingsChoices.autoUpdateHours,
                selected = s.home.autoUpdateEveryHours,
                label = SettingsChoices::autoUpdateLabel,
                onSelect = { h -> vm.update { it.copy(home = it.home.copy(autoUpdateEveryHours = h)) } },
            )

            SettingsHeader("Unduhan")
            SwitchRow(
                title = "Hanya Wi-Fi",
                subtitle = "Unduhan berhenti dan menunggu saat memakai data seluler atau Wi-Fi berkuota, lalu lanjut sendiri di Wi-Fi.",
                checked = s.downloads.wifiOnly,
                onChange = { on -> vm.update { it.copy(downloads = it.downloads.copy(wifiOnly = on)) } },
            )
            HorizontalDivider()
            StepperRow(
                title = "Unduhan bersamaan",
                subtitle = "Jumlah tugas yang berjalan sekaligus (1-8).",
                value = s.downloads.maxConcurrentTasks,
                range = 1..8,
                onChange = { n -> vm.update { it.copy(downloads = it.downloads.copy(maxConcurrentTasks = n)) } },
            )
            HorizontalDivider()
            StepperRow(
                title = "Koneksi per file",
                subtitle = "Lebih banyak bisa lebih cepat, tapi sebagian situs menolak (1-16).",
                value = s.downloads.connectionsPerFile,
                range = 1..16,
                onChange = { n -> vm.update { it.copy(downloads = it.downloads.copy(connectionsPerFile = n)) } },
            )
            HorizontalDivider()
            ChoiceRow(
                title = "Kualitas unduhan bawaan",
                options = SettingsChoices.qualityPreferences,
                selected = s.downloads.defaultQuality.takeIf { it in SettingsChoices.qualityPreferences } ?: QualityPreference.HIGHEST,
                label = SettingsChoices::qualityLabel,
                onSelect = { q -> vm.update { it.copy(downloads = it.downloads.copy(defaultQuality = q)) } },
            )
            HorizontalDivider()
            ChoiceRow(
                title = "Resolusi tujuan (pilihan Otomatis)",
                options = SettingsChoices.preferredHeights,
                selected = s.downloads.preferredHeight,
                label = SettingsChoices::heightLabel,
                onSelect = { h -> vm.update { it.copy(downloads = it.downloads.copy(preferredHeight = h)) } },
            )
            HorizontalDivider()
            ChoiceRow(
                title = "Batas kecepatan",
                options = SettingsChoices.speedLimitKbps,
                selected = s.downloads.speedLimitKbps,
                label = SettingsChoices::speedLabel,
                onSelect = { k -> vm.update { it.copy(downloads = it.downloads.copy(speedLimitKbps = k)) } },
            )

            SettingsHeader("Alat uji")
            TextButton(onClick = onOpenDownloadTest, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Layar uji unduhan (tambah unduhan lewat link) ›")
            }
            TextButton(onClick = onOpenPlayerTest, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Layar uji pemutar ›")
            }
        }
    }
}
