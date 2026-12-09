// app/src/main/java/id/yomi/app/ui/DownloadTaskCard.kt
package id.yomi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.yomi.app.download.progress.TestRow

/** Satu kartu unduhan: judul, status, persen, bar, byte, kecepatan, galat atau lokasi, dan tombol aksi. */
@Composable
fun DownloadTaskCard(
    row: TestRow,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onSkipTrack: () -> Unit,
    onPlay: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(row.statusText, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = if (row.indeterminate) "…" else "${row.percent}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (row.indeterminate) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(
                    progress = { row.percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(row.progressText, style = MaterialTheme.typography.bodySmall)
            if (row.speedText.isNotEmpty()) {
                Text(
                    text = "${row.speedText}  ·  sisa ${row.etaText}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            row.error?.let { error ->
                SelectionContainer {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            row.question?.let { question ->
                Text(question, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            }
            row.pauseNote?.let { note ->
                Text(note, style = MaterialTheme.typography.bodySmall)
            }
            row.warning?.let { warning ->
                Text("Peringatan: $warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            row.savedTo?.let { path ->
                SelectionContainer {
                    Text("Tersimpan: $path", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (row.canPause || row.canResume || row.canRetry || row.canCancel || row.savedTo != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (row.savedTo != null) TextButton(onClick = onPlay) { Text("Putar") }
                    if (row.canPause) TextButton(onClick = onPause) { Text("Jeda") }
                    row.skipLabel?.let { label -> TextButton(onClick = onSkipTrack) { Text(label) } }
                    if (row.canResume) TextButton(onClick = onResume) { Text(row.resumeLabel) }
                    if (row.canRetry) TextButton(onClick = onRetry) { Text("Coba lagi") }
                    if (row.canCancel) TextButton(onClick = onCancel) { Text("Batal") }
                }
            }
        }
    }
}
