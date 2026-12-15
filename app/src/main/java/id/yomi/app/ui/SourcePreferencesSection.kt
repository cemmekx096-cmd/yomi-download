// app/src/main/java/id/yomi/app/ui/SourcePreferencesSection.kt
package id.yomi.app.ui

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceManager
import androidx.preference.TwoStatePreference
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource

private const val TAG = "YomiSourcePrefs"

/**
 * Pengaturan milik sumber (yang didaftarkan lewat setupPreferenceScreen), digambar ulang dengan Compose.
 * Didukung: pilihan (ListPreference), saklar (Switch/CheckBox), dan teks (EditTextPreference). Jenis lain
 * ditampilkan sebagai "belum didukung". Nilai disimpan ke berkas preferensi sumber yang sama dengan
 * yang dibaca extension.
 */
@Composable
fun SourcePreferencesSection(source: AnimeHttpSource) {
    if (source !is ConfigurableAnimeSource) return
    val context = LocalContext.current
    val built = remember(source) {
        runCatching {
            val manager = PreferenceManager(context)
            manager.sharedPreferencesName = "source_${source.id}"
            val screen = manager.createPreferenceScreen(context)
            source.setupPreferenceScreen(screen)
            (0 until screen.preferenceCount).map { screen.getPreference(it) }
        }.onFailure { Log.w(TAG, "Gagal menyiapkan pengaturan ${source.name}: $it", it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pengaturan ${source.name}", style = MaterialTheme.typography.titleMedium)
        built.fold(
            onSuccess = { prefs ->
                if (prefs.isEmpty()) Text("Sumber ini tidak punya pengaturan.", style = MaterialTheme.typography.bodySmall)
                prefs.forEach { PreferenceRow(it) }
            },
            onFailure = {
                Text(
                    "Pengaturan gagal dimuat: ${it.message ?: it.javaClass.simpleName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            },
        )
    }
}

@Composable
private fun PreferenceRow(pref: Preference) {
    val title = pref.title?.toString().orEmpty().ifEmpty { pref.key.orEmpty() }
    when (pref) {
        is ListPreference -> ListRow(title, pref)
        is TwoStatePreference -> SwitchRow(title, pref)
        is EditTextPreference -> TextRow(title, pref)
        else -> Text("$title (jenis pengaturan ini belum didukung)", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ListRow(title: String, pref: ListPreference) {
    var value by remember(pref) { mutableStateOf(pref.value) }
    var open by remember(pref) { mutableStateOf(false) }
    val labels = pref.entries?.map { it.toString() }.orEmpty()
    val values = pref.entryValues?.map { it.toString() }.orEmpty()
    val shown = values.indexOf(value).let { if (it >= 0 && it < labels.size) labels[it] else value.orEmpty() }

    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = { open = true }, enabled = pref.isEnabled) { Text(shown.ifEmpty { "Pilih" }) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            labels.forEachIndexed { i, label ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        open = false
                        val picked = values.getOrNull(i) ?: return@DropdownMenuItem
                        if (pref.callChangeListener(picked)) {
                            pref.value = picked
                            value = picked
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, pref: TwoStatePreference) {
    var checked by remember(pref) { mutableStateOf(pref.isChecked) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            enabled = pref.isEnabled,
            onCheckedChange = { next ->
                if (pref.callChangeListener(next)) {
                    pref.isChecked = next
                    checked = next
                }
            },
        )
    }
}

@Composable
private fun TextRow(title: String, pref: EditTextPreference) {
    var text by remember(pref) { mutableStateOf(pref.text.orEmpty()) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(title) },
            enabled = pref.isEnabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { if (pref.callChangeListener(text)) pref.text = text },
            enabled = pref.isEnabled,
            modifier = Modifier.padding(top = 2.dp),
        ) { Text("Simpan") }
    }
}
