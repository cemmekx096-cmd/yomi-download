// path: app/src/main/java/id/yomi/app/ui/anime/EpisodeDownloadIndicator.kt
package id.yomi.app.ui.anime

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.Episode

/**
 * Ikon unduh di ujung kanan baris episode: belum diunduh, antre/menggabungkan (spinner), mengunduh dan
 * dijeda (cincin persen), selesai (centang), gagal. Ketuk ikon "belum diunduh" langsung memulai;
 * keadaan lain membuka menu aksi. Stateless selain status menu terbuka.
 */
@Composable
fun EpisodeDownloadIndicator(
    episode: Episode,
    onAction: (EpisodeDownloadAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val indicator = downloadIndicator(episode.downloadState)
    val actions = downloadActionsFor(episode.downloadState)
    var menuOpen by remember { mutableStateOf(false) }
    val description = indicatorDescription(indicator, episode.downloadPercent)

    Box(modifier = modifier) {
        IconButton(
            onClick = {
                if (indicator == DownloadIndicator.START) {
                    onAction(EpisodeDownloadAction.START)
                } else {
                    menuOpen = true
                }
            },
        ) {
            IndicatorGlyph(episode = episode, indicator = indicator, description = description)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(actionLabel(action))) },
                    onClick = {
                        menuOpen = false
                        onAction(action)
                    },
                )
            }
        }
    }
}

@Composable
private fun IndicatorGlyph(episode: Episode, indicator: DownloadIndicator, description: String) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(28.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (indicator) {
            DownloadIndicator.START -> Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
            )
            DownloadIndicator.SPINNER -> CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
            )
            DownloadIndicator.RING -> CircularProgressIndicator(
                progress = { downloadFraction(episode) },
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
            )
            DownloadIndicator.RING_PAUSED -> {
                CircularProgressIndicator(
                    progress = { downloadFraction(episode) },
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = scheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
            }
            DownloadIndicator.DONE -> Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = scheme.primary,
            )
            DownloadIndicator.FAILED -> Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = scheme.error,
            )
        }
    }
}

@Composable
private fun indicatorDescription(indicator: DownloadIndicator, percent: Int): String = when (indicator) {
    DownloadIndicator.START -> stringResource(R.string.anime_dl_start)
    DownloadIndicator.SPINNER -> stringResource(R.string.anime_dl_queued)
    DownloadIndicator.RING -> stringResource(R.string.anime_dl_progress, percent.coerceIn(0, 100))
    DownloadIndicator.RING_PAUSED -> stringResource(R.string.anime_dl_paused, percent.coerceIn(0, 100))
    DownloadIndicator.DONE -> stringResource(R.string.anime_dl_done)
    DownloadIndicator.FAILED -> stringResource(R.string.anime_dl_failed)
}

@StringRes
private fun actionLabel(action: EpisodeDownloadAction): Int = when (action) {
    EpisodeDownloadAction.START -> R.string.anime_dl_start
    EpisodeDownloadAction.PAUSE -> R.string.anime_dl_action_pause
    EpisodeDownloadAction.RESUME -> R.string.anime_dl_action_resume
    EpisodeDownloadAction.CANCEL -> R.string.anime_dl_action_cancel
    EpisodeDownloadAction.DELETE -> R.string.anime_dl_action_delete
    EpisodeDownloadAction.RETRY -> R.string.anime_dl_action_retry
}
