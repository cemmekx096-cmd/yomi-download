// path: app/src/main/java/id/yomi/app/ui/updates/UpdatesScreen.kt
package id.yomi.app.ui.updates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DatedGroup
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.ui.component.DatedPosterGrid
import id.yomi.app.ui.component.EmptyState
import id.yomi.app.ui.component.ErrorState
import id.yomi.app.ui.component.LoadingPosterGrid
import id.yomi.app.ui.theme.YomiTheme

/**
 * Layar Diperbarui: hanya anime yang disukai dan punya episode baru, per tanggal, dengan lencana angka.
 * Stateless. Padding dari cangkang dipasang pemanggil lewat [modifier].
 */
@Composable
fun UpdatesScreen(
    state: UpdatesUiState,
    actions: UpdatesActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tab_updates),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = actions::onRefresh, enabled = !state.isRefreshing) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.updates_refresh),
                )
            }
        }
        // Tinggi tetap supaya isi tidak bergeser saat indikator muncul.
        Box(modifier = Modifier.height(4.dp)) {
            if (state.isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            UpdatesContent(state = state, actions = actions)
        }
    }
}

@Composable
private fun UpdatesContent(state: UpdatesUiState, actions: UpdatesActions) {
    val error = state.error
    when {
        state.isLoading -> LoadingPosterGrid(modifier = Modifier.fillMaxSize())
        error != null -> ErrorState(message = error, onRetry = actions::onRefresh)
        state.isEmpty -> EmptyState(message = stringResource(R.string.updates_empty))
        else -> DatedPosterGrid(
            groups = state.groups,
            onSeries = actions::onSeries,
            modifier = Modifier.fillMaxSize(),
            relativeDates = state.relativeDates,
            datePattern = state.datePattern,
        )
    }
}

private val previewActions = object : UpdatesActions {
    override fun onRefresh() = Unit
    override fun onSeries(id: SeriesId) = Unit
}

private fun item(index: Int, newEpisodes: Int) = SeriesSummary(
    id = SeriesId("demo:$index"),
    sourceId = SourceId("demo"),
    title = "Judul uji nomor $index",
    coverUrl = null,
    badges = PosterBadges(isFavorite = true, newEpisodeCount = newEpisodes),
)

@Preview(showBackground = true, name = "Berisi")
@Composable
private fun UpdatesScreenPreview() {
    val today = System.currentTimeMillis().let { it - it % 86_400_000L }
    YomiTheme(display = DisplaySettings()) {
        UpdatesScreen(
            state = UpdatesUiState(
                groups = listOf(
                    DatedGroup(today, listOf(item(1, 2), item(2, 1))),
                    DatedGroup(today - 86_400_000L, listOf(item(3, 5))),
                ),
            ),
            actions = previewActions,
        )
    }
}

@Preview(showBackground = true, name = "Kosong")
@Composable
private fun UpdatesScreenEmptyPreview() {
    YomiTheme(display = DisplaySettings()) {
        UpdatesScreen(state = UpdatesUiState(), actions = previewActions)
    }
}
