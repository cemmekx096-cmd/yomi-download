// path: app/src/main/java/id/yomi/app/ui/home/HomeScreen.kt
package id.yomi.app.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.yomi.app.R
import id.yomi.app.contract.DisplaySettings
import id.yomi.app.contract.PosterBadges
import id.yomi.app.contract.SeriesId
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.contract.SourceId
import id.yomi.app.ui.component.EmptyState
import id.yomi.app.ui.component.LoadingPosterGrid
import id.yomi.app.ui.component.PillMenuItem
import id.yomi.app.ui.component.PosterGrid
import id.yomi.app.ui.component.SearchPill
import id.yomi.app.ui.theme.YomiTheme

/**
 * Layar Home: bilah pencarian, tiga tab (Disukai, Dari perangkat, Unduhan), dan grid poster.
 * Stateless. Padding dari cangkang dipasang pemanggil lewat [modifier].
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SearchPill(
            query = state.query,
            onQueryChange = actions::onQuery,
            placeholder = stringResource(R.string.home_search_hint),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            menuItems = listOf(
                PillMenuItem(
                    label = stringResource(R.string.home_menu_settings),
                    onClick = actions::onSettings,
                ),
            ),
        )
        HomeTabs(selected = state.tab, onTab = actions::onTab)
        Box(modifier = Modifier.weight(1f)) {
            HomeContent(state = state, actions = actions)
        }
    }
}

@StringRes
private fun HomeTab.labelRes(): Int = when (this) {
    HomeTab.FAVORITES -> R.string.home_tab_favorites
    HomeTab.LOCAL -> R.string.home_tab_local
    HomeTab.DOWNLOADED -> R.string.home_tab_downloaded
}

@Composable
private fun HomeTabs(selected: HomeTab, onTab: (HomeTab) -> Unit) {
    TabRow(selectedTabIndex = selected.ordinal) {
        HomeTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onTab(tab) },
                text = { Text(stringResource(tab.labelRes())) },
            )
        }
    }
}

@Composable
private fun HomeContent(state: HomeUiState, actions: HomeActions) {
    val items = state.itemsOfTab()
    val error = state.error
    when {
        state.isLoading -> LoadingPosterGrid(modifier = Modifier.fillMaxSize())
        error != null -> EmptyState(message = error)
        items.isEmpty() -> EmptyState(message = emptyMessage(state))
        else -> PosterGrid(
            items = items,
            onSeries = actions::onSeries,
            modifier = Modifier.fillMaxSize(),
            // Hati hanya di tab Unduhan (anime yang disukai); teks "N ep" juga hanya di sana.
            showHeart = state.tab == HomeTab.DOWNLOADED,
            showDownloadedCount = state.tab == HomeTab.DOWNLOADED,
        )
    }
}

@Composable
private fun emptyMessage(state: HomeUiState): String = when {
    state.isSearching -> stringResource(R.string.home_empty_search, state.query.trim())
    state.tab == HomeTab.FAVORITES -> stringResource(R.string.home_empty_favorites)
    state.tab == HomeTab.LOCAL -> stringResource(R.string.home_empty_local)
    else -> stringResource(R.string.home_empty_downloaded)
}

private val previewActions = object : HomeActions {
    override fun onTab(tab: HomeTab) = Unit
    override fun onQuery(text: String) = Unit
    override fun onSeries(id: SeriesId) = Unit
    override fun onSettings() = Unit
}

private fun previewItem(index: Int, badges: PosterBadges) = SeriesSummary(
    id = SeriesId("demo:$index"),
    sourceId = SourceId("demo"),
    title = "Judul uji nomor $index",
    coverUrl = null,
    badges = badges,
)

@Preview(showBackground = true, name = "Disukai")
@Composable
private fun HomeScreenPreview() {
    YomiTheme(display = DisplaySettings()) {
        HomeScreen(
            state = HomeUiState(
                favorites = listOf(
                    previewItem(1, PosterBadges(isFavorite = true, newEpisodeCount = 2, watchedPercent = 41)),
                    previewItem(2, PosterBadges(isFavorite = true, isCompleted = true, watchedPercent = 100)),
                    previewItem(3, PosterBadges(isFavorite = true)),
                ),
            ),
            actions = previewActions,
        )
    }
}

@Preview(showBackground = true, name = "Kosong")
@Composable
private fun HomeScreenEmptyPreview() {
    YomiTheme(display = DisplaySettings()) {
        HomeScreen(state = HomeUiState(tab = HomeTab.LOCAL), actions = previewActions)
    }
}
