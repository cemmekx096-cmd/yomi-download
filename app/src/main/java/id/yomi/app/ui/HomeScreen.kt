package id.yomi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import eu.kanade.tachiyomi.animesource.model.SAnime
import id.yomi.app.contract.SeriesSummary
import id.yomi.app.library.SeriesIds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpen: (sourceKey: String, ref: String) -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    val gridState = rememberLazyGridState()

    // Muat halaman berikutnya saat sudah dekat ujung daftar.
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - 8
        }
    }
    LaunchedEffect(nearEnd, vm.items.size) {
        if (nearEnd) vm.loadNext()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Yomi") }) },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (vm.tab == HomeViewModel.Tab.EXPLORE && vm.sourceKeys.size > 1) {
                SourcePicker(vm)
            }
            ScrollableTabRow(selectedTabIndex = vm.tab.ordinal, edgePadding = 0.dp) {
                Tab(
                    selected = vm.tab == HomeViewModel.Tab.EXPLORE,
                    onClick = { vm.selectTab(HomeViewModel.Tab.EXPLORE) },
                    text = { Text("Jelajahi") },
                )
                Tab(
                    selected = vm.tab == HomeViewModel.Tab.FAVORITES,
                    onClick = { vm.selectTab(HomeViewModel.Tab.FAVORITES) },
                    text = { Text("Disukai (${vm.favorites.size})") },
                )
                Tab(
                    selected = vm.tab == HomeViewModel.Tab.UPDATES,
                    onClick = { vm.selectTab(HomeViewModel.Tab.UPDATES) },
                    text = { Text("Diperbarui") },
                )
                Tab(
                    selected = vm.tab == HomeViewModel.Tab.DOWNLOADS,
                    onClick = { vm.selectTab(HomeViewModel.Tab.DOWNLOADS) },
                    text = { Text("Unduhan") },
                )
                Tab(
                    selected = vm.tab == HomeViewModel.Tab.LOCAL,
                    onClick = { vm.selectTab(HomeViewModel.Tab.LOCAL) },
                    text = { Text("Dari perangkat") },
                )
            }
            when (vm.tab) {
                HomeViewModel.Tab.EXPLORE -> ExploreGrid(vm, gridState) { ref -> onOpen(vm.selectedKey, ref) }
                HomeViewModel.Tab.FAVORITES -> SeriesGrid(
                    series = vm.favorites,
                    emptyText = "Belum ada anime yang disukai. Buka sebuah anime lalu ketuk \"Suka\".",
                    onClick = { series -> SeriesIds.parse(series.id.value)?.let { onOpen(it.first, it.second) } },
                )
                HomeViewModel.Tab.UPDATES -> UpdatesTab(onOpen)
                HomeViewModel.Tab.DOWNLOADS -> DownloadsTab(onOpen)
                HomeViewModel.Tab.LOCAL -> LocalTab(onOpen)
            }
        }
    }
}

@Composable
private fun ExploreGrid(vm: HomeViewModel, gridState: androidx.compose.foundation.lazy.grid.LazyGridState, onOpen: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        state = gridState,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(vm.items, key = { it.url }) { anime ->
            AnimeCard(anime = anime, onClick = { onOpen(anime.url) })
        }
        if (vm.loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        vm.error?.let { message ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Gagal memuat: $message", color = MaterialTheme.colorScheme.error)
                    Button(onClick = vm::retry, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Coba lagi")
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeriesGrid(series: List<SeriesSummary>, emptyText: String, onClick: ((SeriesSummary) -> Unit)?) {
    if (series.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(series, key = { it.id.value }) { series ->
            val badges = listOfNotNull(
                series.badges.newEpisodeCount.takeIf { it > 0 }?.let { "$it baru" },
                series.badges.watchedPercent.takeIf { it > 0 }?.let { if (series.badges.isCompleted) "Selesai" else "$it%" },
            ).joinToString(" · ")
            Column(Modifier.clickable(enabled = onClick != null) { onClick?.invoke(series) }) {
                AsyncImage(
                    model = series.coverUrl,
                    contentDescription = series.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Text(
                    text = series.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (badges.isNotEmpty()) {
                    Text(badges, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun AnimeCard(anime: SAnime, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = anime.thumbnail_url,
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Text(
            text = anime.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Deretan pilihan sumber; hanya tampil bila sumber lebih dari satu. */
@Composable
private fun SourcePicker(vm: HomeViewModel) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rowItems(vm.sourceKeys, key = { it }) { key ->
            androidx.compose.material3.FilterChip(
                selected = key == vm.selectedKey,
                onClick = { vm.selectSource(key) },
                label = { Text(vm.displayName(key)) },
            )
        }
    }
}
