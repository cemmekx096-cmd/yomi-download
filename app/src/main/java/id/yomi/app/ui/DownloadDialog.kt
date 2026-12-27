// app/src/main/java/id/yomi/app/ui/DownloadDialog.kt
package id.yomi.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.yomi.app.adapter.DownloadChoices
import id.yomi.app.adapter.EnqueueFailedException
import id.yomi.app.adapter.EpisodeSelection
import id.yomi.app.adapter.PlayDecision
import id.yomi.app.contract.DownloadRequest
import id.yomi.app.contract.Episode
import id.yomi.app.contract.EpisodeDownloadState
import id.yomi.app.contract.EpisodeId
import id.yomi.app.contract.EpisodeListOptions
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.VideoVariant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Step { PICK_EPISODES, PICK_QUALITY, WORKING }

/**
 * Dialog Unduh untuk halaman anime: pilih episode, pilih kualitas (berlaku untuk semua episode terpilih;
 * episode yang tak punya persis kualitas itu memakai yang terdekat), lalu masuk antrean. Hanya memakai
 * kontrak layanan (`downloads.options` dan `downloads.enqueue`), jadi dialog bisa diganti tanpa mengubah penyambung.
 */
@Composable
fun DownloadDialog(seriesId: SeriesId, onDismiss: () -> Unit) {
    val services = LocalYomiServices.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(Step.PICK_EPISODES) }
    var episodes by remember { mutableStateOf<List<Episode>?>(null) }
    var selected by remember { mutableStateOf<Set<EpisodeId>>(emptySet()) }
    var variants by remember { mutableStateOf<List<VideoVariant>>(emptyList()) }
    var variantId by remember { mutableStateOf<String?>(null) }
    var loadingOptions by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(seriesId) {
        episodes = services.library.observeEpisodes(seriesId, EpisodeListOptions()).first()
    }

    val list = episodes
    val ordered = if (list == null) emptyList() else EpisodeSelection.ordered(list, selected)

    AlertDialog(
        onDismissRequest = { if (step != Step.WORKING) onDismiss() },
        title = { Text(if (step == Step.PICK_QUALITY) "Pilih kualitas" else "Unduh episode") },
        text = {
            when {
                step == Step.WORKING -> Text("Meminta link ke sumber dan menambah ke antrean (${ordered.size} episode)...")
                step == Step.PICK_QUALITY -> QualityList(variants, variantId, onSelect = { variantId = it }, error = error)
                list == null -> Text("Memuat daftar episode...")
                list.isEmpty() -> Text("Belum ada episode. Segarkan halaman anime dulu.")
                else -> EpisodeChecklist(
                    list = list,
                    selected = selected,
                    onChange = { selected = it },
                    error = error,
                )
            }
        },
        confirmButton = {
            when (step) {
                Step.PICK_EPISODES -> TextButton(
                    enabled = ordered.isNotEmpty() && !loadingOptions,
                    onClick = {
                        error = null
                        loadingOptions = true
                        scope.launch {
                            try {
                                variants = services.downloads.options(ordered.first()).qualities
                                variantId = null
                                step = Step.PICK_QUALITY
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message ?: e.javaClass.simpleName
                            } finally {
                                loadingOptions = false
                            }
                        }
                    },
                ) { Text(if (loadingOptions) "Memuat..." else "Lanjut (${ordered.size})") }

                Step.PICK_QUALITY -> TextButton(
                    onClick = {
                        step = Step.WORKING
                        scope.launch {
                            val requests = ordered.map { DownloadRequest(episodeId = it, videoVariantId = variantId) }
                            val message = try {
                                DownloadChoices.summary(services.downloads.enqueue(requests).size, emptyList())
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: EnqueueFailedException) {
                                e.message.orEmpty()
                            } catch (e: Exception) {
                                "Gagal menambah unduhan: ${e.message ?: e.javaClass.simpleName}"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            onDismiss()
                        }
                    },
                ) { Text("Unduh ${ordered.size} episode") }

                Step.WORKING -> Unit
            }
        },
        dismissButton = {
            if (step == Step.PICK_QUALITY) {
                TextButton(onClick = { step = Step.PICK_EPISODES }) { Text("Kembali") }
            } else if (step == Step.PICK_EPISODES) {
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

@Composable
private fun EpisodeChecklist(list: List<Episode>, selected: Set<EpisodeId>, onChange: (Set<EpisodeId>) -> Unit, error: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = { onChange(EpisodeSelection.all(list)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text("Semua") }
        TextButton(onClick = { onChange(EpisodeSelection.unwatched(list)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text("Belum ditonton") }
        TextButton(onClick = { onChange(EpisodeSelection.notDownloaded(list)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text("Belum diunduh") }
        TextButton(onClick = { onChange(emptySet()) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text("Kosongkan") }
    }
    LazyColumn(Modifier.heightIn(max = 360.dp)) {
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
        }
        items(list, key = { it.id.value }) { episode ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onChange(EpisodeSelection.toggle(selected, episode.id)) },
            ) {
                Checkbox(checked = episode.id in selected, onCheckedChange = { onChange(EpisodeSelection.toggle(selected, episode.id)) })
                Text(
                    PlayDecision.episodeName(episode.title, episode.number) + stateNote(episode.downloadState),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun stateNote(state: EpisodeDownloadState): String = when (state) {
    EpisodeDownloadState.NONE -> ""
    EpisodeDownloadState.COMPLETED -> "   (sudah diunduh)"
    EpisodeDownloadState.FAILED -> "   (gagal sebelumnya)"
    else -> "   (di antrean)"
}

@Composable
private fun QualityList(variants: List<VideoVariant>, chosen: String?, onSelect: (String?) -> Unit, error: String?) {
    LazyColumn(Modifier.heightIn(max = 360.dp)) {
        item {
            Text(
                "Dipakai untuk semua episode terpilih. Bila sebuah episode tidak punya persis pilihan ini, dipakai yang terdekat.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        item { QualityRow("Otomatis (sesuai Pengaturan > Unduhan)", chosen == null) { onSelect(null) } }
        items(variants, key = { it.id }) { v ->
            QualityRow(v.label, chosen == v.id) { onSelect(v.id) }
        }
    }
}

@Composable
private fun QualityRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
