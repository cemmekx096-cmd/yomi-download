package id.yomi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import id.yomi.app.player.EpisodeProgressView
import eu.kanade.tachiyomi.animesource.model.SAnime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onPlay: (PlayRequest.Stream) -> Unit,
    vm: DetailViewModel = viewModel(),
) {
    val detail = vm.detail

    // Baca ulang catatan tontonan tiap layar ini kembali tampil (setelah menonton).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshProgress()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    vm.pendingChoice?.let { choice ->
        AlertDialog(
            onDismissRequest = { vm.dismissChoice() },
            title = { Text(if (choice.purpose == DetailViewModel.Purpose.PLAY) "Putar dengan kualitas" else "Unduh dengan kualitas") },
            text = {
                LazyColumn {
                    items(choice.options) { option ->
                        TextButton(onClick = { vm.choose(option) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = option.label + if (option == choice.recommended) "   (disarankan)" else "",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { vm.dismissChoice() }) { Text("Batal") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.title ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    TextButton(onClick = vm::toggleFavorite, enabled = vm.canFavorite) {
                        Text(if (vm.isFavorite) "♥ Disukai" else "♡ Suka")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        floatingActionButton = {
            vm.resume?.let { info ->
                ExtendedFloatingActionButton(
                    onClick = { if (vm.resolvingUrl == null) vm.playResume(onPlay) },
                ) { Text(info.text) }
            }
        },
    ) { padding ->
        when {
            detail == null && vm.error != null -> Column(
                Modifier.padding(padding).fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Gagal memuat: ${vm.error}", color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::load, modifier = Modifier.padding(top = 8.dp)) { Text("Coba lagi") }
            }

            detail == null -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            else -> LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Header(detail) }

                detail.description?.takeIf { it.isNotBlank() }?.let { text ->
                    item { Text(text.trim(), style = MaterialTheme.typography.bodyMedium) }
                }

                item {
                    Text(
                        text = "Episode (${vm.episodes.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                vm.playError?.let { msg ->
                    item { Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                }

                if (vm.episodes.isEmpty()) {
                    item { Text("Belum ada episode.", style = MaterialTheme.typography.bodyMedium) }
                } else {
                    items(vm.episodes, key = { it.url }) { episode ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val view = EpisodeProgressView.of(vm.progress[episode.url])
                                Column(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                                    Text(
                                        text = episode.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.alpha(if (view?.watched == true) 0.5f else 1f),
                                    )
                                    if (view != null) {
                                        Text(
                                            text = view.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        view.fraction?.let { f ->
                                            LinearProgressIndicator(
                                                progress = { f },
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            )
                                        }
                                    }
                                }
                                if (vm.resolvingUrl == episode.url) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    Row {
                                        TextButton(
                                            onClick = { vm.download(episode) },
                                            enabled = vm.resolvingUrl == null,
                                        ) { Text(if (episode.url in vm.queuedUrls) "Antre ✓" else "Unduh") }
                                        TextButton(
                                            onClick = { vm.play(episode, onPlay) },
                                            enabled = vm.resolvingUrl == null,
                                        ) { Text("Putar") }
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
}

@Composable
private fun Header(anime: SAnime) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AsyncImage(
            model = anime.thumbnail_url,
            contentDescription = anime.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(130.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(anime.title, style = MaterialTheme.typography.titleLarge)
            Text(statusLabel(anime.status), style = MaterialTheme.typography.bodyMedium)
            anime.genre?.takeIf { it.isNotBlank() }?.let {
                Text("Genre: $it", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun statusLabel(status: Int): String = when (status) {
    SAnime.ONGOING -> "Status: Berlangsung"
    SAnime.COMPLETED -> "Status: Selesai"
    SAnime.ON_HIATUS -> "Status: Akan datang"
    else -> "Status: -"
}
