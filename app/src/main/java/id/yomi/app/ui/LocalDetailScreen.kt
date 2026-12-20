// app/src/main/java/id/yomi/app/ui/LocalDetailScreen.kt
package id.yomi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.yomi.app.library.DetailProgress
import id.yomi.app.local.LocalIds
import id.yomi.app.player.EpisodeProgressView

/** Halaman anime dari folder di perangkat: sampul, daftar episode (file), progres, dan putar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalDetailScreen(
    onBack: () -> Unit,
    onPlay: (PlayRequest.Stream) -> Unit,
    vm: LocalDetailViewModel = viewModel(),
) {
    val series = vm.series
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(series?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    TextButton(onClick = vm::toggleFavorite, enabled = series != null) {
                        Text(if (series?.isFavorite == true) "♥ Disukai" else "♡ Suka")
                    }
                },
            )
        },
        floatingActionButton = {
            vm.resume?.let { info ->
                ExtendedFloatingActionButton(onClick = { vm.playResume(onPlay) }) { Text(info.text) }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AsyncImage(
                        model = series?.coverUrl,
                        contentDescription = series?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(130.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(series?.title.orEmpty(), style = MaterialTheme.typography.titleLarge)
                        Text("Dari perangkat", style = MaterialTheme.typography.bodyMedium)
                        Text("${vm.episodes.size} episode", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            vm.error?.let { msg ->
                item { Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
            if (vm.episodes.isEmpty()) {
                item {
                    Text(
                        "Belum ada episode. Pindai ulang di tab Dari perangkat bila file baru ditambahkan.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(vm.episodes, key = { it.episodeId }) { episode ->
                    val uri = LocalIds.uriOf(episode.episodeId)
                    val view = EpisodeProgressView.of(uri?.let { vm.progress[it] })
                    Column(Modifier.clickable { vm.play(episode, onPlay) }) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text(
                                text = "${DetailProgress.formatNumber(episode.number)}. ${episode.title.orEmpty()}",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.alpha(if (view?.watched == true) 0.5f else 1f),
                            )
                            if (view != null) {
                                Text(view.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                view.fraction?.let { f ->
                                    LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
