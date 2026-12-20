package id.yomi.app.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary

/** Grid poster, 4 kolom bawaan. Stateless: semua data dan aksi datang dari luar. */
@Composable
fun PosterGrid(
    items: List<SeriesSummary>,
    onSeries: (SeriesId) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 4,
    showHeart: Boolean = false,
    showNewEpisodeBadge: Boolean = true,
    showDownloadedCount: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(12.dp),
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.id.value }) { series ->
            PosterCard(
                series = series,
                onClick = { onSeries(series.id) },
                showHeart = showHeart,
                showNewEpisodeBadge = showNewEpisodeBadge,
                showDownloadedCount = showDownloadedCount,
            )
        }
    }
}
